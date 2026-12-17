package com.example.hydration

import com.example.hydration.data.DefaultWaterLogRepository
import com.example.hydration.data.NoOpWaterLogRepository
import com.example.hydration.data.WaterLogDao
import com.example.hydration.data.WaterLogEntity
import com.example.hydration.data.WaterLogValidation
import com.example.settings.data.AppSettings
import com.example.settings.data.HydrationTargetMode
import com.example.settings.data.HydrationVolumeUnit
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Pure-JVM tests verifying WaterLogRepository validation, label sanitization,
 * NoOpWaterLogRepository defaults, and AppSettings default hydration interface implementations.
 */
class WaterLogRepositoryValidationTest {

    private class FakeWaterLogDao : WaterLogDao {
        private var nextId = 1L
        private val rows = MutableStateFlow<List<WaterLogEntity>>(emptyList())

        override fun observeByDate(epochDay: Long): Flow<List<WaterLogEntity>> =
            rows.map { list -> list.filter { it.date == epochDay }.sortedWith(compareBy({ it.loggedAt }, { it.id })) }

        override fun observeFromDate(minEpochDay: Long): Flow<List<WaterLogEntity>> =
            rows.map { list -> list.filter { it.date >= minEpochDay }.sortedWith(compareBy({ it.date }, { it.loggedAt }, { it.id })) }

        override fun observeTotalMlByDate(epochDay: Long): Flow<Int> =
            rows.map { list -> list.filter { it.date == epochDay }.sumOf { it.amountMl } }

        override suspend fun getTotalMlByDateSync(epochDay: Long): Int =
            rows.value.filter { it.date == epochDay }.sumOf { it.amountMl }

        override fun observeLatestByDate(epochDay: Long): Flow<WaterLogEntity?> =
            rows.map { list ->
                list.filter { it.date == epochDay }
                    .sortedWith(compareByDescending<WaterLogEntity> { it.loggedAt }.thenByDescending { it.id })
                    .firstOrNull()
            }

        override suspend fun getLatestByDateSync(epochDay: Long): WaterLogEntity? =
            rows.value.filter { it.date == epochDay }
                .sortedWith(compareByDescending<WaterLogEntity> { it.loggedAt }.thenByDescending { it.id })
                .firstOrNull()

        override suspend fun getByIdSync(id: Long): WaterLogEntity? =
            rows.value.firstOrNull { it.id == id }

        override suspend fun getByDateSync(epochDay: Long): List<WaterLogEntity> =
            rows.value.filter { it.date == epochDay }.sortedWith(compareBy({ it.loggedAt }, { it.id }))

        override suspend fun getInRangeSync(startEpochDay: Long, endEpochDay: Long): List<WaterLogEntity> =
            rows.value.filter { it.date in startEpochDay..endEpochDay }
                .sortedWith(compareBy({ it.date }, { it.loggedAt }, { it.id }))

        override suspend fun insert(entry: WaterLogEntity): Long {
            val id = nextId++
            rows.value = rows.value + entry.copy(id = id)
            return id
        }

        override suspend fun update(entry: WaterLogEntity) {
            rows.value = rows.value.map { if (it.id == entry.id) entry else it }
        }

        override suspend fun deleteById(id: Long): Int {
            val before = rows.value.size
            rows.value = rows.value.filterNot { it.id == id }
            return before - rows.value.size
        }

        override suspend fun countAllSync(): Int = rows.value.size
    }

    @Test
    fun `insert rejects non-positive or excessive amount_ml`() {
        val repo = DefaultWaterLogRepository(FakeWaterLogDao())
        for (invalid in listOf(0, -1, -500, 10_001, Int.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repo.insert(epochDay = 20050L, amountMl = invalid, loggedAtMs = 1_000L) }
            }
        }
    }

    @Test
    fun `insert accepts boundary amounts 1 and 10000`() = runBlocking {
        val repo = DefaultWaterLogRepository(FakeWaterLogDao())
        val id1 = repo.insert(epochDay = 20050L, amountMl = WaterLogValidation.MIN_AMOUNT_ML, loggedAtMs = 1_000L)
        val id2 = repo.insert(epochDay = 20050L, amountMl = WaterLogValidation.MAX_AMOUNT_ML, loggedAtMs = 2_000L)

        assertEquals(1, repo.getByIdSync(id1)?.amountMl)
        assertEquals(10_000, repo.getByIdSync(id2)?.amountMl)
        assertEquals(10_001, repo.getTotalMlByDateSync(20050L))
    }

    @Test
    fun `update validates amount_ml and sanitizes label`() = runBlocking {
        val repo = DefaultWaterLogRepository(FakeWaterLogDao())
        val id = repo.insert(epochDay = 20050L, amountMl = 250, loggedAtMs = 1_000L, label = "  Morning  ")
        val saved = repo.getByIdSync(id)!!
        assertEquals("Morning", saved.label)

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repo.update(saved.copy(amountMl = 0)) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repo.update(saved.copy(amountMl = 10_001)) }
        }

        repo.update(saved.copy(amountMl = 500, label = "   \t\n  "))
        assertNull(repo.getByIdSync(id)?.label)
        assertEquals(500, repo.getByIdSync(id)?.amountMl)
    }

    @Test
    fun `label sanitization trims, converts blank to null, and caps at 60 chars`() = runBlocking {
        val repo = DefaultWaterLogRepository(FakeWaterLogDao())
        val blankId = repo.insert(epochDay = 20050L, amountMl = 250, loggedAtMs = 1_000L, label = "   ")
        val nullId = repo.insert(epochDay = 20050L, amountMl = 250, loggedAtMs = 2_000L, label = null)
        val longLabel = "  " + "a".repeat(58) + "   " + "b".repeat(20) + "  "
        val longId = repo.insert(epochDay = 20050L, amountMl = 250, loggedAtMs = 3_000L, label = longLabel)

        assertNull(repo.getByIdSync(blankId)?.label)
        assertNull(repo.getByIdSync(nullId)?.label)
        val storedLong = repo.getByIdSync(longId)?.label!!
        assertEquals(58, storedLong.length) // "a".repeat(58) + 2 spaces trimmedEnd cleanly
        assertEquals("a".repeat(58), storedLong)

        val exact60 = "x".repeat(75)
        val exactId = repo.insert(epochDay = 20050L, amountMl = 250, loggedAtMs = 4_000L, label = exact60)
        assertEquals("x".repeat(60), repo.getByIdSync(exactId)?.label)
    }

    @Test
    fun `NoOpWaterLogRepository and AppSettings hydration defaults compile and return safe defaults`() = runBlocking {
        assertEquals(0, NoOpWaterLogRepository.observeTotalMlByDate(20050L).first())
        assertEquals(emptyList<WaterLogEntity>(), NoOpWaterLogRepository.observeByDate(20050L).first())
        assertNull(NoOpWaterLogRepository.observeLatestByDate(20050L).first())
        assertEquals(0, NoOpWaterLogRepository.countAllSync())

        // Verify minimal existing AppSettings fake compiles with default hydration methods
        val minimalFake = object : AppSettings {
            override val themeMode = MutableStateFlow(ThemeMode.LIGHT)
            override fun setThemeMode(mode: ThemeMode) {}
            override val profileSettings = MutableStateFlow(ProfileSettings())
            override fun updateProfileSettings(settings: ProfileSettings) {}
            override val profileSaved = MutableStateFlow(false)
            override fun setProfileSaved(saved: Boolean) {}
            override val firstRunDone = MutableStateFlow(false)
            override fun setFirstRunDone(done: Boolean) {}
            override fun isFirstRunDoneSync() = false
            override val calorieTargetKcal = MutableStateFlow<Double?>(null)
            override fun setCalorieTargetKcal(target: Double?) {}
            override val energyMigrationPromptDone = MutableStateFlow(false)
            override fun setEnergyMigrationPromptDone(done: Boolean) {}
            override val foodSourceFilter = MutableStateFlow("ALL")
            override fun setFoodSourceFilter(source: String) {}
            override val exerciseSourceFilter = MutableStateFlow("ALL")
            override fun setExerciseSourceFilter(source: String) {}
            override val workoutsTabMode = MutableStateFlow(com.example.settings.data.WorkoutsTabMode.LIBRARY)
            override fun setWorkoutsTabMode(mode: com.example.settings.data.WorkoutsTabMode) {}
            override val muscleMapCollapsed = MutableStateFlow(false)
            override fun setMuscleMapCollapsed(collapsed: Boolean) {}
            override val onlineBarcodeLookupEnabled = MutableStateFlow(true)
            override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) {}
        }

        assertEquals(false, minimalFake.hydrationEnabled.value)
        assertEquals(HydrationTargetMode.AUTO, minimalFake.hydrationTargetMode.value)
        assertEquals(2500, minimalFake.hydrationCustomTargetMl.value)
        assertEquals(500, minimalFake.hydrationTrainingExtraMl.value)
        assertEquals(HydrationVolumeUnit.ML, minimalFake.hydrationVolumeUnit.value)
    }
}
