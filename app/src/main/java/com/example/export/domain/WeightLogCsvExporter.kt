package com.example.export.domain

import com.example.settings.domain.WeightUnit
import com.example.util.PinnedLocaleFormatters
import com.example.weight.data.WeightEntryEntity
import com.example.weight.data.WeightEntryRepository
import com.example.workoutlog.domain.POUNDS_TO_KG
import com.example.workoutlog.domain.kgToDisplay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import kotlin.math.max

internal object WeightLogCsvExporter {

    private const val PROGRESS_BATCH_SIZE = 25
    private val TIME_FORMATTER = PinnedLocaleFormatters.dateOfPattern(
        "HH:mm",
        PinnedLocaleFormatters.NUMBER_LOCALE
    )
    private val FORMULA_PREFIXES = charArrayOf('=', '+', '-', '@', '\t', '\r')

    data class Bounds(
        val earliestDate: LocalDate?,
        val latestDate: LocalDate?
    )

    suspend fun loadEntries(
        repository: WeightEntryRepository?
    ): List<WeightEntryEntity> {
        if (repository == null) return emptyList()
        return repository.getAllAscSync()
            .sortedWith(compareBy<WeightEntryEntity> { it.date }.thenBy { it.id })
    }

    fun computeBounds(entries: List<WeightEntryEntity>): Bounds {
        if (entries.isEmpty()) return Bounds(earliestDate = null, latestDate = null)
        var minDay = Long.MAX_VALUE
        var maxDay = Long.MIN_VALUE
        for (entry in entries) {
            if (entry.date < minDay) minDay = entry.date
            if (entry.date > maxDay) maxDay = entry.date
        }
        return Bounds(
            earliestDate = LocalDate.ofEpochDay(minDay),
            latestDate = LocalDate.ofEpochDay(maxDay)
        )
    }

    fun countInRange(
        entries: List<WeightEntryEntity>,
        startEpochDay: Long,
        endEpochDay: Long
    ): Int {
        if (startEpochDay > endEpochDay) return 0
        return entries.count { it.date in startEpochDay..endEpochDay }
    }

    suspend fun export(
        request: PendingExportRequest,
        repository: WeightEntryRepository?,
        clock: Clock,
        csvWriter: CsvWriter,
        onProgress: (ExportProgress) -> Unit
    ): ExportExecutionResult {
        val startEpoch = request.resolvedRange.startEpochDay
        val endEpoch = request.resolvedRange.endEpochDay

        val rows = loadEntries(repository)
            .asSequence()
            .filter { it.date in startEpoch..endEpoch }
            .sortedWith(compareBy<WeightEntryEntity> { it.date }.thenBy { it.id })
            .toList()

        val estimatedTotal = rows.size
        onProgress(ExportProgress(request.datasetType, request.suggestedFileName, 0, estimatedTotal))

        csvWriter.writeHeader(ExportCsvConstants.WEIGHT_LOG_HEADER)

        var exportedRows = 0
        for (entry in rows) {
            currentCoroutineContext().ensureActive()
            csvWriter.writeRow(formatRow(entry = entry, clock = clock))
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
        entry: WeightEntryEntity,
        clock: Clock,
        sourceToken: String = ""
    ): List<String> {
        val dateStr = LocalDate.ofEpochDay(entry.date).toString()
        val timeStr = if (entry.createdAt <= 0L) {
            ""
        } else {
            Instant.ofEpochMilli(entry.createdAt)
                .atZone(clock.zone)
                .toLocalTime()
                .format(TIME_FORMATTER)
        }
        val weightKgStr = formatWeightTwoDecimals(entry.weightKg)
        val weightLbStr = formatWeightTwoDecimals(kgToDisplay(entry.weightKg, WeightUnit.LB))
        val safeSource = neutralizeFormulaCell(sourceToken)
        val safeNote = neutralizeFormulaCell(entry.note.orEmpty())

        return listOf(
            dateStr,
            timeStr,
            weightKgStr,
            weightLbStr,
            safeSource,
            safeNote
        )
    }

    internal fun formatWeightTwoDecimals(value: Double): String {
        if (!value.isFinite()) return ""
        val normalized = if (value == 0.0) 0.0 else value
        return BigDecimal.valueOf(normalized)
            .setScale(2, RoundingMode.HALF_UP)
            .toPlainString()
    }

    internal fun lbToKgExact(pounds: Double): Double = pounds * POUNDS_TO_KG

    internal fun neutralizeFormulaCell(value: String): String {
        if (value.isEmpty()) return ""
        return if (value[0] in FORMULA_PREFIXES) {
            "'$value"
        } else {
            value
        }
    }
}
