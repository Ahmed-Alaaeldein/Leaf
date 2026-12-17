package com.example.export.domain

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
import kotlin.math.abs

class WeightLogCsvExportTest {

    private val fixedToday = LocalDate.of(2026, 3, 15)
    private val fixedClock = Clock.fixed(
        fixedToday.atTime(10, 0).toInstant(ZoneOffset.UTC),
        ZoneOffset.UTC
    )

    @Test
    fun `column order and header match exact spec and emit UTF-8 BOM with CRLF`() = runBlocking {
        val targetDate = LocalDate.of(2026, 3, 1)
        val repo = InMemoryWeightEntryRepo(
            listOf(
                WeightEntryEntity(
                    id = 1L,
                    date = targetDate.toEpochDay(),
                    weightKg = 80.5,
                    note = null,
                    createdAt = targetDate.atTime(7, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
                )
            )
        )
        val gatherer = buildGatherer(repo)
        val out = ByteArrayOutputStream()
        val result = gatherer.export(
            PendingExportRequest(
                datasetType = ExportDatasetType.WEIGHT_LOG,
                resolvedRange = ExportDateRange(targetDate, targetDate),
                includeEmptyDays = false,
                suggestedFileName = ExportDatasetType.WEIGHT_LOG.suggestedFileName(targetDate, targetDate)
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
        assertEquals("date,time,weight_kg,weight_lb,source,note", lines[0])
        assertEquals(
            listOf("date", "time", "weight_kg", "weight_lb", "source", "note"),
            ExportCsvConstants.WEIGHT_LOG_HEADER
        )
        assertEquals(
            "weight_log_2026-03-01.csv",
            ExportDatasetType.WEIGHT_LOG.suggestedFileName(targetDate, targetDate)
        )
        assertEquals(
            "weight_log_2026-03-01_2026-03-15.csv",
            ExportDatasetType.WEIGHT_LOG.suggestedFileName(targetDate, fixedToday)
        )
    }

    @Test
    fun `manual entry 80_5 kg on 2026-03-01 at 07_30 formats exact columns and empty time or source cleanly`() =
        runBlocking {
            val d1 = LocalDate.of(2026, 3, 1)
            val d2 = LocalDate.of(2026, 3, 2)
            val e1 = WeightEntryEntity(
                id = 1L,
                date = d1.toEpochDay(),
                weightKg = 80.5,
                note = null,
                createdAt = d1.atTime(7, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
            )
            val e2 = WeightEntryEntity(
                id = 2L,
                date = d2.toEpochDay(),
                weightKg = 80.0,
                note = "morning",
                createdAt = 0L // unknown time -> ""
            )

            // Verify raw row helper with explicit MANUAL source token (entity itself has no source column)
            val rowWithSource = WeightLogCsvExporter.formatRow(
                entry = e1,
                sourceToken = "MANUAL"
            )
            assertEquals("2026-03-01,,80.50,177.47,MANUAL,", rowWithSource.joinToString(","))

            // Verify end-to-end DB entity export under LB display preference (must still export both kg and lb)
            val settings = FakeExportAppSettings(
                initialProfile = ProfileSettings(weightUnit = WeightUnit.LB)
            )
            val gatherer = buildGatherer(InMemoryWeightEntryRepo(listOf(e2, e1)), appSettings = settings)
            val out = ByteArrayOutputStream()
            val res = gatherer.export(
                PendingExportRequest(
                    datasetType = ExportDatasetType.WEIGHT_LOG,
                    resolvedRange = ExportDateRange(d1, d2),
                    includeEmptyDays = false,
                    suggestedFileName = "weight.csv"
                ),
                out
            )
            assertEquals(2, res.exportedRows)
            val lines = stripBomAndSplitLines(out.toByteArray())
            assertEquals(3, lines.size)
            // WeightEntryEntity has no source column, so source is empty ("")
            assertEquals("2026-03-01,,80.50,177.47,,", lines[1])
            assertEquals("2026-03-02,,80.00,176.37,,morning", lines[2])
        }

    @Test
    fun `entry whose createdAt falls on a different day than its date still gives an empty time`() = runBlocking {
        val logDate = LocalDate.of(2026, 3, 1)
        val savedLaterDay = LocalDate.of(2026, 3, 5)
        val entry = WeightEntryEntity(
            id = 10L,
            date = logDate.toEpochDay(),
            weightKg = 80.5,
            note = null,
            createdAt = savedLaterDay.atTime(19, 45).toInstant(ZoneOffset.UTC).toEpochMilli()
        )
        val gatherer = buildGatherer(InMemoryWeightEntryRepo(listOf(entry)))
        val out = ByteArrayOutputStream()
        val res = gatherer.export(
            PendingExportRequest(
                datasetType = ExportDatasetType.WEIGHT_LOG,
                resolvedRange = ExportDateRange(logDate, logDate),
                includeEmptyDays = false,
                suggestedFileName = "weight_cross_day.csv"
            ),
            out
        )
        assertEquals(1, res.exportedRows)
        val lines = stripBomAndSplitLines(out.toByteArray())
        assertEquals(2, lines.size)
        assertEquals("2026-03-01,,80.50,177.47,,", lines[1])
    }

    @Test
    fun `pound conversion round-trips within 0_01 lb regardless of user unit`() = runBlocking {
        val samplePounds = listOf(100.0, 150.25, 177.47, 220.5)
        val entries = samplePounds.mapIndexed { idx, lb ->
            WeightEntryEntity(
                id = idx + 1L,
                date = fixedToday.minusDays((samplePounds.size - idx).toLong()).toEpochDay(),
                weightKg = WeightLogCsvExporter.lbToKgExact(lb),
                note = null,
                createdAt = 0L
            )
        }
        val gatherer = buildGatherer(
            repo = InMemoryWeightEntryRepo(entries),
            appSettings = FakeExportAppSettings(ProfileSettings(weightUnit = WeightUnit.LB))
        )
        val out = ByteArrayOutputStream()
        gatherer.export(
            PendingExportRequest(
                datasetType = ExportDatasetType.WEIGHT_LOG,
                resolvedRange = ExportDateRange(fixedToday.minusDays(10), fixedToday),
                includeEmptyDays = false,
                suggestedFileName = "weight_lb_roundtrip.csv"
            ),
            out
        )
        val rows = parseAllRecords(out.toByteArray()).drop(1)
        assertEquals(samplePounds.size, rows.size)
        for ((idx, expectedLb) in samplePounds.withIndex()) {
            val actualLb = rows[idx][3].toDouble()
            assertTrue(
                "Expected lb=$expectedLb within 0.01, got $actualLb",
                abs(actualLb - expectedLb) <= 0.01
            )
        }
    }

    @Test
    fun `escapes note commas quotes and newlines per RFC 4180 and neutralizes formula injection`() =
        runBlocking {
            val d1 = LocalDate.of(2026, 3, 1)
            val d2 = LocalDate.of(2026, 3, 2)
            val d3 = LocalDate.of(2026, 3, 3)
            val d4 = LocalDate.of(2026, 3, 4)
            val d5 = LocalDate.of(2026, 3, 5)
            val d6 = LocalDate.of(2026, 3, 6)

            val trickyNote = "Post-run, \"fasted\"\nFelt strong"
            val entries = listOf(
                WeightEntryEntity(1L, d1.toEpochDay(), 75.0, trickyNote, 0L),
                WeightEntryEntity(2L, d2.toEpochDay(), 75.1, "=1+1", 0L),
                WeightEntryEntity(3L, d3.toEpochDay(), 75.2, "+SUM(A1:A2)", 0L),
                WeightEntryEntity(4L, d4.toEpochDay(), 75.3, "-10+5", 0L),
                WeightEntryEntity(5L, d5.toEpochDay(), 75.4, "@HYPERLINK(\"http://x\")", 0L),
                WeightEntryEntity(6L, d6.toEpochDay(), 75.5, "=1,\"a\"", 0L)
            )
            val gatherer = buildGatherer(InMemoryWeightEntryRepo(entries))
            val out = ByteArrayOutputStream()
            val res = gatherer.export(
                PendingExportRequest(
                    datasetType = ExportDatasetType.WEIGHT_LOG,
                    resolvedRange = ExportDateRange(d1, d6),
                    includeEmptyDays = false,
                    suggestedFileName = "weight_notes.csv"
                ),
                out
            )
            assertEquals(6, res.exportedRows)

            val rawWithoutBom = String(out.toByteArray().copyOfRange(3, out.size()), StandardCharsets.UTF_8)
            assertTrue(rawWithoutBom.contains("\"Post-run, \"\"fasted\"\"\nFelt strong\""))

            val parsedRows = parseAllRecords(out.toByteArray()).drop(1)
            assertEquals(6, parsedRows.size)
            assertEquals(trickyNote, parsedRows[0][5])
            assertEquals("'=1+1", parsedRows[1][5])
            assertEquals("'+SUM(A1:A2)", parsedRows[2][5])
            assertEquals("'-10+5", parsedRows[3][5])
            assertEquals("'@HYPERLINK(\"http://x\")", parsedRows[4][5])
            assertEquals("'=1,\"a\"", parsedRows[5][5])
        }

    @Test
    fun `respects inclusive date range, ascending date sort order, and ALL_TIME span`() = runBlocking {
        val d1 = fixedToday.minusDays(10)
        val d2 = fixedToday.minusDays(5)
        val d3 = fixedToday
        val repo = InMemoryWeightEntryRepo(
            listOf(
                WeightEntryEntity(3L, d3.toEpochDay(), 79.0, "d3", 0L),
                WeightEntryEntity(1L, d1.toEpochDay(), 81.0, "d1", 0L),
                WeightEntryEntity(2L, d2.toEpochDay(), 80.0, "d2", 0L)
            )
        )
        val gatherer = buildGatherer(repo)

        val allTimeAvailability = gatherer.checkAvailability(ExportDatePreset.ALL_TIME, d1, d3)
        assertEquals(d1, allTimeAvailability.earliestWeightDate)
        assertEquals(d3, allTimeAvailability.latestWeightDate)
        assertEquals(3, allTimeAvailability.weightEntryCount)
        assertTrue(allTimeAvailability.hasWeightEntries)

        val resolvedAllTime = gatherer.resolveDatasetRange(
            datasetType = ExportDatasetType.WEIGHT_LOG,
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
                datasetType = ExportDatasetType.WEIGHT_LOG,
                resolvedRange = subRange,
                includeEmptyDays = false,
                suggestedFileName = "weight_range.csv"
            ),
            out
        )
        assertEquals(2, res.exportedRows)
        val rows = parseAllRecords(out.toByteArray()).drop(1)
        assertEquals(listOf(d2.toString(), d3.toString()), rows.map { it[0] })
    }

    @Test
    fun `arabic locale keeps Latin ASCII digits and dot decimal separator`() = runBlocking {
        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            val targetDate = LocalDate.of(2026, 3, 1)
            val entry = WeightEntryEntity(
                id = 1L,
                date = targetDate.toEpochDay(),
                weightKg = 80.5,
                note = "وزن الصباح",
                createdAt = targetDate.atTime(7, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
            )
            val gatherer = buildGatherer(InMemoryWeightEntryRepo(listOf(entry)))
            val out = ByteArrayOutputStream()
            val res = gatherer.export(
                PendingExportRequest(
                    datasetType = ExportDatasetType.WEIGHT_LOG,
                    resolvedRange = ExportDateRange(targetDate, targetDate),
                    includeEmptyDays = false,
                    suggestedFileName = "weight_ar.csv"
                ),
                out
            )
            assertEquals(1, res.exportedRows)
            val lines = stripBomAndSplitLines(out.toByteArray())
            assertEquals("2026-03-01,,80.50,177.47,,وزن الصباح", lines[1])
            assertFalse(Regex("""[\u0660-\u0669\u06F0-\u06F9]""").containsMatchIn(lines[1]))
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @Test
    fun `empty range writes BOM and header only with zero exported rows`() = runBlocking {
        val repo = InMemoryWeightEntryRepo(
            listOf(
                WeightEntryEntity(
                    id = 1L,
                    date = fixedToday.minusDays(20).toEpochDay(),
                    weightKg = 75.0,
                    note = "old",
                    createdAt = 0L
                )
            )
        )
        val gatherer = buildGatherer(repo)
        val availability = gatherer.checkAvailability(ExportDatePreset.TODAY, fixedToday, fixedToday)
        assertEquals(0, availability.weightEntryCount)
        assertFalse(availability.hasWeightEntries)

        val out = ByteArrayOutputStream()
        val res = gatherer.export(
            PendingExportRequest(
                datasetType = ExportDatasetType.WEIGHT_LOG,
                resolvedRange = ExportDateRange(fixedToday, fixedToday),
                includeEmptyDays = false,
                suggestedFileName = "weight_empty.csv"
            ),
            out
        )
        assertEquals(0, res.exportedRows)
        val lines = stripBomAndSplitLines(out.toByteArray())
        assertEquals(1, lines.size)
        assertEquals("date,time,weight_kg,weight_lb,source,note", lines[0])
    }

    private fun buildGatherer(
        repo: WeightEntryRepository,
        appSettings: AppSettings = FakeExportAppSettings()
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
        weightEntryRepository = repo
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

    private fun parseAllRecords(bytes: ByteArray): List<List<String>> {
        assertTrue("Expected UTF-8 BOM", bytes.size >= 3)
        val text = String(bytes.copyOfRange(3, bytes.size), StandardCharsets.UTF_8)
        val records = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val currentCell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        currentCell.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    currentCell.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(currentCell.toString())
                        currentCell.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < text.length && text[i + 1] == '\n') {
                            i++
                        }
                        currentRow.add(currentCell.toString())
                        currentCell.setLength(0)
                        records.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(currentCell.toString())
                        currentCell.setLength(0)
                        records.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> currentCell.append(ch)
                }
            }
            i++
        }
        if (currentCell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentCell.toString())
            records.add(currentRow.toList())
        }
        return records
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
