package com.example.export.domain

import com.example.bodymeasurements.data.BodyMeasurementRepository
import com.example.bodymeasurements.domain.BodyMeasurementImportStatus
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.bodymeasurements.domain.BodyMeasurementSourceType
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.FoodNutrientDetail
import com.example.foods.data.FoodPortionEntity
import com.example.foods.data.FoodsRepository
import com.example.foods.data.ImportState
import com.example.foods.data.NutrientEntity
import com.example.foods.domain.FoodSourceCount
import com.example.settings.data.AppSettings
import com.example.settings.data.CircumferenceUnit
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import com.example.settings.domain.HeightUnit
import com.example.settings.domain.WeightUnit
import com.example.targets.data.NutrientTargetsRepository
import com.example.targets.data.ReferenceValuesRepository
import com.example.targets.domain.MacroTargetSettings
import com.example.targets.domain.NutrientCatalogItem
import com.example.targets.domain.NutrientTargetSetting
import com.example.targets.domain.ReferenceValuesData
import com.example.targets.domain.TargetStorageData
import com.example.weight.data.WeightEntryEntity
import com.example.weight.data.WeightEntryRepository
import com.example.workoutlog.data.PreviousSessionSummary
import com.example.workoutlog.data.WorkoutLogRepository
import com.example.workoutlog.data.WorkoutSessionWithExercises
import com.example.workouts.data.ExerciseListItem
import com.example.workouts.data.ExerciseMediaEntity
import com.example.workouts.data.ExerciseMuscleEntity
import com.example.workouts.data.ExercisePackMetaEntity
import com.example.workouts.data.ExerciseRecordEntity
import com.example.workouts.data.ExerciseRepository
import com.example.workouts.data.FilterOption
import com.example.workouts.data.ImportReport
import com.example.workouts.data.SourceFilterOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

class BodyMeasurementsCsvExportTest {

    private val fixedToday = LocalDate.of(2026, 4, 15)
    private val fixedClock = Clock.fixed(
        fixedToday.atTime(10, 0).toInstant(ZoneOffset.UTC),
        ZoneOffset.UTC
    )

    @Test
    fun `column order and header match exact spec and emit UTF-8 BOM with CRLF`() = runBlocking {
        val repo = InMemoryBodyMeasurementRepo(
            listOf(
                record(
                    id = 1L,
                    metricType = BodyMeasurementMetricType.WEIGHT,
                    valueCanonical = 75.5,
                    epochDay = fixedToday.toEpochDay(),
                    measuredAtMs = fixedToday.atTime(7, 45).toInstant(ZoneOffset.UTC).toEpochMilli(),
                    sourceType = BodyMeasurementSourceType.MANUAL,
                    importStatus = BodyMeasurementImportStatus.ADOPTED
                )
            )
        )
        val gatherer = buildGatherer(repo)
        val out = ByteArrayOutputStream()
        val result = gatherer.export(
            PendingExportRequest(
                datasetType = ExportDatasetType.BODY_MEASUREMENTS,
                resolvedRange = ExportDateRange(fixedToday, fixedToday),
                includeEmptyDays = false,
                suggestedFileName = ExportDatasetType.BODY_MEASUREMENTS.suggestedFileName(fixedToday, fixedToday)
            ),
            out
        )

        assertEquals(1, result.exportedRows)
        val bytes = out.toByteArray()
        assertArrayEquals(
            byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()),
            bytes.copyOfRange(0, 3)
        )
        val rawText = String(bytes.copyOfRange(3, bytes.size), StandardCharsets.UTF_8)
        assertTrue(rawText.contains("\r\n"))
        val lines = rawText.split("\r\n").filter { it.isNotEmpty() }
        assertEquals(2, lines.size)
        assertEquals("date,time,metric,value,unit,source,status,is_unusual", lines[0])
        assertEquals(
            listOf("date", "time", "metric", "value", "unit", "source", "status", "is_unusual"),
            ExportCsvConstants.BODY_MEASUREMENTS_HEADER
        )
        assertEquals("body_measurements_2026-04-15.csv", ExportDatasetType.BODY_MEASUREMENTS.suggestedFileName(fixedToday, fixedToday))
        assertEquals(
            "body_measurements_2026-04-01_2026-04-15.csv",
            ExportDatasetType.BODY_MEASUREMENTS.suggestedFileName(LocalDate.of(2026, 4, 1), fixedToday)
        )
    }

    @Test
    fun `exports one row per non-dismissed measurement, keeps ADOPTED and PENDING, excludes DISMISSED and weight_entries, and omits derived WHR`() =
        runBlocking {
            val day = fixedToday.toEpochDay()
            val repo = InMemoryBodyMeasurementRepo(
                listOf(
                    record(
                        id = 1L,
                        metricType = BodyMeasurementMetricType.WAIST_CIRCUMFERENCE,
                        valueCanonical = 82.5,
                        epochDay = day,
                        measuredAtMs = 0L, // unknown time -> ""
                        sourceType = BodyMeasurementSourceType.MANUAL,
                        sourceLabel = null,
                        importStatus = BodyMeasurementImportStatus.ADOPTED,
                        isUnusual = false
                    ),
                    record(
                        id = 2L,
                        metricType = BodyMeasurementMetricType.HIP_CIRCUMFERENCE,
                        valueCanonical = 98.0,
                        epochDay = day,
                        measuredAtMs = fixedToday.atTime(9, 15).toInstant(ZoneOffset.UTC).toEpochMilli(),
                        sourceType = BodyMeasurementSourceType.MANUAL,
                        sourceLabel = "Home tape",
                        importStatus = BodyMeasurementImportStatus.ADOPTED,
                        isUnusual = false
                    ),
                    record(
                        id = 3L,
                        metricType = BodyMeasurementMetricType.BODY_FAT,
                        valueCanonical = 52.0,
                        epochDay = day,
                        measuredAtMs = fixedToday.atTime(18, 5).toInstant(ZoneOffset.UTC).toEpochMilli(),
                        sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                        sourcePackage = "com.withings.wiscale2",
                        sourceLabel = "Withings",
                        importStatus = BodyMeasurementImportStatus.PENDING,
                        isUnusual = true
                    ),
                    record(
                        id = 4L,
                        metricType = BodyMeasurementMetricType.WEIGHT,
                        valueCanonical = 77.0,
                        epochDay = day,
                        measuredAtMs = fixedToday.atTime(8, 0).toInstant(ZoneOffset.UTC).toEpochMilli(),
                        sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                        sourcePackage = "com.example.ignored",
                        sourceLabel = "Ignored Scale",
                        importStatus = BodyMeasurementImportStatus.DISMISSED,
                        isUnusual = false
                    )
                )
            )
            // Seed weight_entries too — must NEVER leak into body_measurements.csv
            val weightRepo = InMemoryWeightEntryRepo(
                listOf(
                    WeightEntryEntity(id = 99L, date = day, weightKg = 74.0, note = "morning", createdAt = 1000L)
                )
            )
            val gatherer = buildGatherer(repo = repo, weightRepo = weightRepo)

            val availability = gatherer.checkAvailability(ExportDatePreset.TODAY, fixedToday, fixedToday)
            assertEquals(3, availability.bodyMeasurementCount)
            assertTrue(availability.hasBodyMeasurements)

            val out = ByteArrayOutputStream()
            val res = gatherer.export(
                PendingExportRequest(
                    datasetType = ExportDatasetType.BODY_MEASUREMENTS,
                    resolvedRange = ExportDateRange(fixedToday, fixedToday),
                    includeEmptyDays = false,
                    suggestedFileName = "body_measurements.csv"
                ),
                out
            )
            assertEquals(3, res.exportedRows)

            val rows = stripBomAndSplitLines(out.toByteArray()).drop(1).map(::parseCsvLine)
            assertEquals(3, rows.size)

            // Sorted by epochDay, measuredAtMs, id -> 0L (waist), 09:15 (hip), 18:05 (body_fat)
            assertEquals(listOf("2026-04-15", "", "WAIST_CIRCUMFERENCE", "82.5", "cm", "manual", "ADOPTED", "false"), rows[0])
            assertEquals(listOf("2026-04-15", "09:15", "HIP_CIRCUMFERENCE", "98", "cm", "Home tape", "ADOPTED", "false"), rows[1])
            assertEquals(listOf("2026-04-15", "18:05", "BODY_FAT", "52", "%", "Withings", "PENDING", "true"), rows[2])
            assertFalse(rows.any { it[2] == "WEIGHT" })
            assertFalse(rows.any { it[2].contains("RATIO", ignoreCase = true) })
        }

    @Test
    fun `respects selected date range inclusive bounds and ALL_TIME resolves body measurement span`() = runBlocking {
        val d1 = fixedToday.minusDays(10)
        val d2 = fixedToday.minusDays(5)
        val d3 = fixedToday
        val repo = InMemoryBodyMeasurementRepo(
            listOf(
                record(1L, BodyMeasurementMetricType.WEIGHT, 70.0, d1.toEpochDay(), d1.atTime(8, 0).toInstant(ZoneOffset.UTC).toEpochMilli()),
                record(2L, BodyMeasurementMetricType.WEIGHT, 71.0, d2.toEpochDay(), d2.atTime(8, 0).toInstant(ZoneOffset.UTC).toEpochMilli()),
                record(3L, BodyMeasurementMetricType.WEIGHT, 72.0, d3.toEpochDay(), d3.atTime(8, 0).toInstant(ZoneOffset.UTC).toEpochMilli()),
                record(
                    id = 4L,
                    metricType = BodyMeasurementMetricType.WEIGHT,
                    valueCanonical = 99.0,
                    epochDay = fixedToday.minusDays(30).toEpochDay(),
                    measuredAtMs = 0L,
                    importStatus = BodyMeasurementImportStatus.DISMISSED
                )
            )
        )
        val gatherer = buildGatherer(repo)

        val allTimeAvailability = gatherer.checkAvailability(ExportDatePreset.ALL_TIME, d1, d3)
        assertEquals(d1, allTimeAvailability.earliestBodyMeasurementDate)
        assertEquals(d3, allTimeAvailability.latestBodyMeasurementDate)
        assertEquals(3, allTimeAvailability.bodyMeasurementCount)

        val resolvedAllTime = gatherer.resolveDatasetRange(
            datasetType = ExportDatasetType.BODY_MEASUREMENTS,
            preset = ExportDatePreset.ALL_TIME,
            customStart = fixedToday,
            customEnd = fixedToday,
            availability = allTimeAvailability
        )
        assertEquals(ExportDateRange(d1, d3), resolvedAllTime)

        val subRange = ExportDateRange(d2, d3)
        val out = ByteArrayOutputStream()
        val res = gatherer.export(
            PendingExportRequest(
                datasetType = ExportDatasetType.BODY_MEASUREMENTS,
                resolvedRange = subRange,
                includeEmptyDays = false,
                suggestedFileName = "body_measurements_range.csv"
            ),
            out
        )
        assertEquals(2, res.exportedRows)
        val rows = stripBomAndSplitLines(out.toByteArray()).drop(1).map(::parseCsvLine)
        assertEquals(listOf(d2.toString(), d3.toString()), rows.map { it[0] })
    }

    @Test
    fun `unit handling converts weight, circumference, and height according to settings under non-US locale`() =
        runBlocking {
            val originalLocale = Locale.getDefault()
            try {
                Locale.setDefault(Locale.forLanguageTag("ar-EG"))
                val day = fixedToday.toEpochDay()
                val timeMs = fixedToday.atTime(6, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
                val repo = InMemoryBodyMeasurementRepo(
                    listOf(
                        record(1L, BodyMeasurementMetricType.WEIGHT, 100.0, day, timeMs),
                        record(2L, BodyMeasurementMetricType.WAIST_CIRCUMFERENCE, 25.4, day, timeMs + 1000L),
                        record(3L, BodyMeasurementMetricType.HEIGHT, 177.8, day, timeMs + 2000L),
                        record(4L, BodyMeasurementMetricType.BODY_FAT, 18.5, day, timeMs + 3000L),
                        record(5L, BodyMeasurementMetricType.BASAL_METABOLIC_RATE, 1650.0, day, timeMs + 4000L),
                        record(6L, BodyMeasurementMetricType.VISCERAL_FAT_LEVEL, 9.0, day, timeMs + 5000L)
                    )
                )
                val settings = FakeExportAppSettings(
                    initialProfile = ProfileSettings(
                        weightUnit = WeightUnit.LB,
                        heightUnit = HeightUnit.FT_IN
                    ),
                    initialCircumferenceUnit = CircumferenceUnit.IN
                )
                val gatherer = buildGatherer(repo = repo, appSettings = settings)
                val out = ByteArrayOutputStream()
                val res = gatherer.export(
                    PendingExportRequest(
                        datasetType = ExportDatasetType.BODY_MEASUREMENTS,
                        resolvedRange = ExportDateRange(fixedToday, fixedToday),
                        includeEmptyDays = false,
                        suggestedFileName = "body_measurements_imperial.csv"
                    ),
                    out
                )
                assertEquals(6, res.exportedRows)
                val rows = stripBomAndSplitLines(out.toByteArray()).drop(1).map(::parseCsvLine)

                assertEquals("WEIGHT", rows[0][2])
                assertEquals("220.462262", rows[0][3])
                assertEquals("lb", rows[0][4])

                assertEquals("WAIST_CIRCUMFERENCE", rows[1][2])
                assertEquals("10", rows[1][3])
                assertEquals("in", rows[1][4])

                assertEquals("HEIGHT", rows[2][2])
                assertEquals("70", rows[2][3])
                assertEquals("in", rows[2][4])

                assertEquals("BODY_FAT", rows[3][2])
                assertEquals("18.5", rows[3][3])
                assertEquals("%", rows[3][4])

                assertEquals("BASAL_METABOLIC_RATE", rows[4][2])
                assertEquals("1650", rows[4][3])
                assertEquals("kcal/day", rows[4][4])

                assertEquals("VISCERAL_FAT_LEVEL", rows[5][2])
                assertEquals("9", rows[5][3])
                assertEquals("level", rows[5][4])

                // Verify ASCII digits and '.' decimal separator even under ar-EG locale
                assertEquals("06:30", rows[0][1])
            } finally {
                Locale.setDefault(originalLocale)
            }
        }

    @Test
    fun `escapes commas and double quotes in source label per RFC 4180 and falls back cleanly`() = runBlocking {
        val day = fixedToday.toEpochDay()
        val repo = InMemoryBodyMeasurementRepo(
            listOf(
                record(
                    id = 1L,
                    metricType = BodyMeasurementMetricType.WEIGHT,
                    valueCanonical = 75.0,
                    epochDay = day,
                    measuredAtMs = fixedToday.atTime(8, 0).toInstant(ZoneOffset.UTC).toEpochMilli(),
                    sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                    sourceLabel = "Withings, \"Pro\" Scale"
                ),
                record(
                    id = 2L,
                    metricType = BodyMeasurementMetricType.WEIGHT,
                    valueCanonical = 75.2,
                    epochDay = day,
                    measuredAtMs = fixedToday.atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli(),
                    sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                    sourcePackage = "com.vendor.scale",
                    sourceLabel = null
                )
            )
        )
        val gatherer = buildGatherer(repo)
        val out = ByteArrayOutputStream()
        gatherer.export(
            PendingExportRequest(
                datasetType = ExportDatasetType.BODY_MEASUREMENTS,
                resolvedRange = ExportDateRange(fixedToday, fixedToday),
                includeEmptyDays = false,
                suggestedFileName = "body_measurements_escape.csv"
            ),
            out
        )
        val lines = stripBomAndSplitLines(out.toByteArray())
        assertEquals(3, lines.size)
        assertTrue(lines[1].contains(",\"Withings, \"\"Pro\"\" Scale\","))
        assertEquals("Withings, \"Pro\" Scale", parseCsvLine(lines[1])[5])
        assertEquals("com.vendor.scale", parseCsvLine(lines[2])[5])
    }

    @Test
    fun `empty range writes BOM and header only with zero exported rows`() = runBlocking {
        val repo = InMemoryBodyMeasurementRepo(
            listOf(
                record(
                    id = 1L,
                    metricType = BodyMeasurementMetricType.WEIGHT,
                    valueCanonical = 75.0,
                    epochDay = fixedToday.minusDays(20).toEpochDay(),
                    measuredAtMs = 0L
                )
            )
        )
        val gatherer = buildGatherer(repo)
        val availability = gatherer.checkAvailability(ExportDatePreset.TODAY, fixedToday, fixedToday)
        assertEquals(0, availability.bodyMeasurementCount)
        assertFalse(availability.hasBodyMeasurements)

        val out = ByteArrayOutputStream()
        val res = gatherer.export(
            PendingExportRequest(
                datasetType = ExportDatasetType.BODY_MEASUREMENTS,
                resolvedRange = ExportDateRange(fixedToday, fixedToday),
                includeEmptyDays = false,
                suggestedFileName = "body_measurements_empty.csv"
            ),
            out
        )
        assertEquals(0, res.exportedRows)
        val lines = stripBomAndSplitLines(out.toByteArray())
        assertEquals(1, lines.size)
        assertEquals("date,time,metric,value,unit,source,status,is_unusual", lines[0])
    }

    private fun record(
        id: Long,
        metricType: BodyMeasurementMetricType,
        valueCanonical: Double,
        epochDay: Long,
        measuredAtMs: Long,
        sourceType: BodyMeasurementSourceType = BodyMeasurementSourceType.MANUAL,
        sourcePackage: String? = null,
        sourceLabel: String? = null,
        importStatus: BodyMeasurementImportStatus = BodyMeasurementImportStatus.ADOPTED,
        isUnusual: Boolean = false
    ) = BodyMeasurementRecord(
        id = id,
        metricType = metricType,
        valueCanonical = valueCanonical,
        unitCode = metricType.canonicalUnit,
        measuredAtMs = measuredAtMs,
        epochDay = epochDay,
        sourceType = sourceType,
        sourcePackage = sourcePackage,
        sourceLabel = sourceLabel,
        hcRecordId = if (sourceType == BodyMeasurementSourceType.HEALTH_CONNECT) "hc_$id" else null,
        importStatus = importStatus,
        isUnusual = isUnusual,
        note = null,
        createdAt = measuredAtMs
    )

    private fun buildGatherer(
        repo: BodyMeasurementRepository,
        appSettings: AppSettings = FakeExportAppSettings(),
        weightRepo: WeightEntryRepository? = null
    ): ExportDataGatherer = ExportDataGatherer(
        diaryRepository = StubDiaryRepo(),
        foodsRepository = StubFoodsRepo(),
        workoutLogRepository = StubWorkoutLogRepo(),
        exerciseRepository = StubExerciseRepo(),
        appSettings = appSettings,
        referenceValuesRepository = StubReferenceValuesRepo(),
        nutrientTargetsRepository = StubNutrientTargetsRepo(),
        clock = fixedClock,
        ioDispatcher = Dispatchers.Unconfined,
        weightEntryRepository = weightRepo,
        bodyMeasurementRepository = repo
    )

    private fun stripBomAndSplitLines(bytes: ByteArray): List<String> {
        assertTrue("Expected UTF-8 BOM", bytes.size >= 3)
        assertArrayEquals(
            byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()),
            bytes.copyOfRange(0, 3)
        )
        return String(bytes.copyOfRange(3, bytes.size), StandardCharsets.UTF_8)
            .split("\r\n")
            .filter { it.isNotEmpty() }
    }

    private fun parseCsvLine(line: String): List<String> {
        val cells = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    current.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        cells.add(current.toString())
                        current.setLength(0)
                    }
                    else -> current.append(ch)
                }
            }
            i++
        }
        cells.add(current.toString())
        return cells
    }

    private class InMemoryBodyMeasurementRepo(
        records: List<BodyMeasurementRecord>
    ) : BodyMeasurementRepository {
        private val flow = MutableStateFlow(records)
        override fun observeAllAdopted(): Flow<List<BodyMeasurementRecord>> =
            flow.map { list -> list.filter { it.importStatus == BodyMeasurementImportStatus.ADOPTED } }
        override fun observeAdoptedForMetric(metricType: BodyMeasurementMetricType): Flow<List<BodyMeasurementRecord>> =
            observeAllAdopted().map { list -> list.filter { it.metricType == metricType } }
        override fun observePending(): Flow<List<BodyMeasurementRecord>> =
            flow.map { list -> list.filter { it.importStatus == BodyMeasurementImportStatus.PENDING } }
        override fun observePendingCount(): Flow<Int> = observePending().map { it.size }
        override suspend fun insertManual(
            metricType: BodyMeasurementMetricType,
            canonicalValue: Double,
            measuredAtMs: Long,
            epochDay: Long,
            note: String?,
            createdAt: Long,
            sourceLabel: String?
        ): Long = 0L
        override suspend fun insertPendingImportsIgnore(records: List<BodyMeasurementRecord>): List<Long> = emptyList()
        override suspend fun getAdoptedByMetricSync(metricType: BodyMeasurementMetricType): List<BodyMeasurementRecord> =
            flow.value.filter { it.metricType == metricType && it.importStatus == BodyMeasurementImportStatus.ADOPTED }
        override suspend fun getPendingSync(): List<BodyMeasurementRecord> =
            flow.value.filter { it.importStatus == BodyMeasurementImportStatus.PENDING }
        override suspend fun getByIdSync(id: Long): BodyMeasurementRecord? = flow.value.firstOrNull { it.id == id }
        override suspend fun getExistingHcRecordIds(metricType: BodyMeasurementMetricType): Set<String> = emptySet()
        override suspend fun getNearbyNonDismissedSync(
            metricType: BodyMeasurementMetricType,
            minTimeMs: Long,
            maxTimeMs: Long
        ): List<BodyMeasurementRecord> = emptyList()
        override suspend fun updateImportStatus(id: Long, status: BodyMeasurementImportStatus) = Unit
        override suspend fun updateImportStatusBatch(ids: List<Long>, status: BodyMeasurementImportStatus) = Unit
        override suspend fun deleteById(id: Long): Int = 0
        override suspend fun countAllSync(): Int = flow.value.size
    }

    private class InMemoryWeightEntryRepo(
        private val entries: List<WeightEntryEntity>
    ) : WeightEntryRepository {
        override fun observeLatest(): Flow<WeightEntryEntity?> = flowOf(entries.maxByOrNull { it.date })
        override fun observeAllAsc(): Flow<List<WeightEntryEntity>> = flowOf(entries.sortedBy { it.date })
        override fun observeAllDesc(): Flow<List<WeightEntryEntity>> = flowOf(entries.sortedByDescending { it.date })
        override suspend fun getAllAscSync(): List<WeightEntryEntity> = entries.sortedBy { it.date }
        override suspend fun getById(id: Long): WeightEntryEntity? = entries.firstOrNull { it.id == id }
        override suspend fun getByDate(epochDay: Long): WeightEntryEntity? = entries.firstOrNull { it.date == epochDay }
        override suspend fun getLatestSync(): WeightEntryEntity? = entries.maxByOrNull { it.date }
        override suspend fun upsertByDate(date: Long, weightKg: Double, note: String?, createdAt: Long): Long = 0L
        override suspend fun updateWeightAndNote(id: Long, weightKg: Double, note: String?): Boolean = false
        override suspend fun restoreIfDateVacant(entry: WeightEntryEntity): Boolean = false
        override suspend fun deleteById(id: Long) = Unit
    }

    private class FakeExportAppSettings(
        initialProfile: ProfileSettings = ProfileSettings(),
        initialCircumferenceUnit: CircumferenceUnit = CircumferenceUnit.CM
    ) : AppSettings {
        override val themeMode = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) { themeMode.value = mode }
        override val profileSettings = MutableStateFlow(initialProfile)
        override fun updateProfileSettings(settings: ProfileSettings) { profileSettings.value = settings }
        override val profileSaved = MutableStateFlow(false)
        override fun setProfileSaved(saved: Boolean) { profileSaved.value = saved }
        override val firstRunDone = MutableStateFlow(true)
        override fun setFirstRunDone(done: Boolean) { firstRunDone.value = done }
        override fun isFirstRunDoneSync(): Boolean = firstRunDone.value
        override val calorieTargetKcal = MutableStateFlow<Double?>(null)
        override fun setCalorieTargetKcal(target: Double?) { calorieTargetKcal.value = target }
        override val energyMigrationPromptDone = MutableStateFlow(true)
        override fun setEnergyMigrationPromptDone(done: Boolean) { energyMigrationPromptDone.value = done }
        override val foodSourceFilter = MutableStateFlow("ALL")
        override fun setFoodSourceFilter(source: String) { foodSourceFilter.value = source }
        override val exerciseSourceFilter = MutableStateFlow("ALL")
        override fun setExerciseSourceFilter(source: String) { exerciseSourceFilter.value = source }
        override val workoutsTabMode = MutableStateFlow(WorkoutsTabMode.LIBRARY)
        override fun setWorkoutsTabMode(mode: WorkoutsTabMode) { workoutsTabMode.value = mode }
        override val muscleMapCollapsed = MutableStateFlow(false)
        override fun setMuscleMapCollapsed(collapsed: Boolean) { muscleMapCollapsed.value = collapsed }
        override val onlineBarcodeLookupEnabled = MutableStateFlow(false)
        override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) { onlineBarcodeLookupEnabled.value = enabled }
        override val circumferenceUnit = MutableStateFlow(initialCircumferenceUnit)
        override fun setCircumferenceUnit(unit: CircumferenceUnit) { circumferenceUnit.value = unit }
    }

    private class StubDiaryRepo : DiaryRepository {
        override fun getEntriesForDate(epochDay: Long): Flow<List<DiaryEntryEntity>> = emptyFlow()
        override fun getEntryById(id: Long): Flow<DiaryEntryEntity?> = emptyFlow()
        override fun getRecentFoodIds(minEpochDay: Long): Flow<List<String>> = emptyFlow()
        override suspend fun insertEntry(entry: DiaryEntryEntity): Long = 0L
        override suspend fun updateEntry(entry: DiaryEntryEntity) = Unit
        override suspend fun deleteEntry(entry: DiaryEntryEntity) = Unit
        override suspend fun deleteEntryById(id: Long) = Unit
        override suspend fun countEntriesForFood(foodId: String): Int = 0
    }

    private class StubFoodsRepo : FoodsRepository {
        override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
        override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
        override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(null)
        override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
        override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> = emptyMap()
        override suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity> = emptyMap()
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount> = emptyList()
        override suspend fun getAllReportableNutrients(): List<NutrientEntity> = emptyList()
        override suspend fun initializeDatabase() = Unit
        override suspend fun seedIfEmpty() = Unit
    }

    private class StubWorkoutLogRepo : WorkoutLogRepository {
        override fun observeWorkout(date: Long): Flow<WorkoutSessionWithExercises?> = flowOf(null)
        override suspend fun getWorkout(date: Long): WorkoutSessionWithExercises? = null
        override suspend fun addExerciseToDay(
            date: Long,
            exerciseKey: String,
            exerciseName: String,
            planSets: Int?,
            planReps: Int?,
            planWeightKg: Double?,
            planDurationSeconds: Int?
        ): Long? = null
        override suspend fun updateExercisePlan(
            exerciseId: Long,
            planSets: Int?,
            planReps: Int?,
            planWeightKg: Double?,
            planDurationSeconds: Int?
        ) = Unit
        override suspend fun deleteExercise(exerciseId: Long) = Unit
        override suspend fun addSet(exerciseId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?): Long = 0L
        override suspend fun editSet(setId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?) = Unit
        override suspend fun deleteSet(setId: Long) = Unit
        override suspend fun setSessionNote(sessionId: Long, note: String?) = Unit
        override suspend fun setExerciseNote(exerciseId: Long, note: String?) = Unit
        override suspend fun deleteWorkout(date: Long) = Unit
        override suspend fun findPreviousSessionSets(exerciseKey: String, beforeDate: Long): PreviousSessionSummary? = null
    }

    private class StubExerciseRepo : ExerciseRepository {
        override fun getExercisesFiltered(
            query: String,
            source: String,
            muscle: String,
            equipment: String,
            regionMuscles: List<String>,
            includeSecondary: Boolean
        ): Flow<List<ExerciseListItem>> = flowOf(emptyList())
        override fun getSourceCounts(): Flow<List<SourceFilterOption>> = flowOf(emptyList())
        override suspend fun getSourceCountsList(): List<SourceFilterOption> = emptyList()
        override fun getPrimaryMuscleCounts(source: String): Flow<List<FilterOption>> = flowOf(emptyList())
        override fun getEquipmentCounts(source: String): Flow<List<FilterOption>> = flowOf(emptyList())
        override suspend fun getExerciseByKey(key: String): ExerciseRecordEntity? = null
        override suspend fun getMusclesForExercise(key: String): List<ExerciseMuscleEntity> = emptyList()
        override suspend fun getMediaForExercise(key: String): List<ExerciseMediaEntity> = emptyList()
        override suspend fun getPackMeta(source: String): ExercisePackMetaEntity? = null
        override suspend fun getExerciseCount(): Int = 0
        override suspend fun importAllPacks(): List<ImportReport> = emptyList()
    }

    private class StubReferenceValuesRepo : ReferenceValuesRepository {
        override fun getReferenceValues(): ReferenceValuesData = ReferenceValuesData()
        override fun getNutrientCatalog(): List<NutrientCatalogItem> = emptyList()
        override fun isReferenceDataAvailable(): Boolean = false
    }

    private class StubNutrientTargetsRepo : NutrientTargetsRepository {
        override val targetStorageData: StateFlow<TargetStorageData> = MutableStateFlow(TargetStorageData())
        override fun saveTargetStorageData(data: TargetStorageData) = Unit
        override fun updateNutrientTarget(key: String, update: (NutrientTargetSetting) -> NutrientTargetSetting) = Unit
        override fun updateMacroSettings(settings: MacroTargetSettings) = Unit
        override fun updateHighlightedNutrients(keys: List<String>) = Unit
        override fun resetAllTargetsToDefaults() = Unit
    }
}
