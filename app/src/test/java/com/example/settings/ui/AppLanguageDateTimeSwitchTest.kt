package com.example.settings.ui

import android.content.Context
import android.provider.Settings
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.diary.ui.DiaryViewModel
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.FoodNutrientDetail
import com.example.foods.data.FoodPortionEntity
import com.example.foods.data.FoodsRepository
import com.example.foods.data.ImportState
import com.example.foods.data.NutrientEntity
import com.example.foods.domain.FoodSourceCount
import com.example.settings.data.AppLanguage
import com.example.settings.data.DefaultAppSettings
import com.example.targets.data.NutrientTargetsRepository
import com.example.targets.data.ReferenceValuesRepository
import com.example.targets.domain.MacroTargetSettings
import com.example.targets.domain.NutrientCatalogItem
import com.example.targets.domain.NutrientTargetSetting
import com.example.targets.domain.ReferenceValuesData
import com.example.targets.domain.TargetStorageData
import com.example.util.AppLocaleHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AppLanguageDateTimeSwitchTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private val fixedClock = Clock.fixed(Instant.parse("2026-12-19T12:00:00Z"), ZoneOffset.UTC)
    private lateinit var previousLocale: Locale
    private var viewModel: DiaryViewModel? = null

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        previousLocale = AppLocaleHolder.current
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(DefaultAppSettings.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "12")
    }

    @After
    fun tearDown() {
        viewModel?.viewModelScope?.cancel()
        viewModel = null
        AppLocaleHolder.current = previousLocale
        Dispatchers.resetMain()
    }

    private fun hasArabicLetter(text: String): Boolean =
        text.any { it in '\u0600'..'\u06FF' }

    private fun hasArabicIndicDigit(text: String): Boolean =
        text.any { it in '\u0660'..'\u0669' || it in '\u06F0'..'\u06F9' }

    private class EmptyDiaryRepo : DiaryRepository {
        override fun getEntriesForDate(epochDay: Long): Flow<List<DiaryEntryEntity>> = flowOf(emptyList())
        override fun getEntryById(id: Long): Flow<DiaryEntryEntity?> = flowOf(null)
        override fun getRecentFoodIds(minEpochDay: Long): Flow<List<String>> = flowOf(emptyList())
        override suspend fun insertEntry(entry: DiaryEntryEntity): Long = 1L
        override suspend fun updateEntry(entry: DiaryEntryEntity) {}
        override suspend fun deleteEntry(entry: DiaryEntryEntity) {}
        override suspend fun deleteEntryById(id: Long) {}
        override suspend fun countEntriesForFood(foodId: String): Int = 0
        override suspend fun getEntriesForDateSync(epochDay: Long): List<DiaryEntryEntity> = emptyList()
        override suspend fun getEntriesForDateAndMealSync(epochDay: Long, meal: String): List<DiaryEntryEntity> = emptyList()
        override suspend fun copyEntries(entries: List<DiaryEntryEntity>): List<Long> = emptyList()
        override suspend fun deleteEntriesByIds(ids: List<Long>) {}
    }

    private class EmptyFoodsRepo : FoodsRepository {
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
        override suspend fun initializeDatabase() {}
        override suspend fun seedIfEmpty() {}
    }

    private class FakeRefRepo : ReferenceValuesRepository {
        override fun getReferenceValues(): ReferenceValuesData = ReferenceValuesData()
        override fun getNutrientCatalog(): List<NutrientCatalogItem> = emptyList()
        override fun isReferenceDataAvailable(): Boolean = true
    }

    private class FakeTargetsRepo : NutrientTargetsRepository {
        override val targetStorageData: StateFlow<TargetStorageData> = MutableStateFlow(TargetStorageData())
        override fun saveTargetStorageData(data: TargetStorageData) {}
        override fun updateNutrientTarget(key: String, update: (NutrientTargetSetting) -> NutrientTargetSetting) {}
        override fun updateMacroSettings(settings: MacroTargetSettings) {}
        override fun updateHighlightedNutrients(keys: List<String>) {}
        override fun resetAllTargetsToDefaults() {}
    }

    @Test
    fun switchingEnglishArabicEnglishUpdatesDiaryDateAndReminderTimeWithoutRestart() = testScope.runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appSettings = DefaultAppSettings(context)
        val morning = LocalTime.of(9, 0)

        appSettings.setAppLanguage(AppLanguage.ENGLISH)
        val vm = DiaryViewModel(
            diaryRepository = EmptyDiaryRepo(),
            foodsRepository = EmptyFoodsRepo(),
            appSettings = appSettings,
            referenceValuesRepository = FakeRefRepo(),
            nutrientTargetsRepository = FakeTargetsRepo(),
            clock = fixedClock
        )
        viewModel = vm

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val enDate = vm.uiState.value.formattedDate
        val enTime = formatLocalTime(context, morning)
        assertTrue("Expected English date containing 'Dec', got '$enDate'", enDate.contains("Dec"))
        assertTrue("Expected ASCII 19 in '$enDate'", enDate.contains("19"))
        assertFalse("Unexpected Arabic-Indic digit in '$enDate'", hasArabicIndicDigit(enDate))
        assertTrue("Expected '9:00' in '$enTime'", enTime.contains("9:00"))
        assertFalse("Expected non-Arabic AM marker in '$enTime'", hasArabicLetter(enTime))
        assertFalse("Unexpected Arabic-Indic digit in '$enTime'", hasArabicIndicDigit(enTime))

        appSettings.setAppLanguage(AppLanguage.ARABIC)
        advanceUntilIdle()

        val arDate = vm.uiState.value.formattedDate
        val arTime = formatLocalTime(context, morning)
        assertTrue("Expected Arabic letters in '$arDate'", hasArabicLetter(arDate))
        assertTrue("Expected ASCII 19 in '$arDate'", arDate.contains("19"))
        assertFalse("Unexpected Arabic-Indic digit in '$arDate'", hasArabicIndicDigit(arDate))
        assertTrue("Expected '9:00' in '$arTime'", arTime.contains("9:00"))
        assertTrue("Expected Arabic AM marker (ص) in '$arTime'", arTime.contains("ص"))
        assertFalse("Unexpected Arabic-Indic digit in '$arTime'", hasArabicIndicDigit(arTime))

        appSettings.setAppLanguage(AppLanguage.ENGLISH)
        advanceUntilIdle()

        val enDateAgain = vm.uiState.value.formattedDate
        val enTimeAgain = formatLocalTime(context, morning)
        assertTrue("Expected English date containing 'Dec', got '$enDateAgain'", enDateAgain.contains("Dec"))
        assertTrue("Expected ASCII 19 in '$enDateAgain'", enDateAgain.contains("19"))
        assertFalse("Unexpected Arabic-Indic digit in '$enDateAgain'", hasArabicIndicDigit(enDateAgain))
        assertTrue("Expected '9:00' in '$enTimeAgain'", enTimeAgain.contains("9:00"))
        assertFalse("Expected non-Arabic AM marker in '$enTimeAgain'", hasArabicLetter(enTimeAgain))
        assertFalse("Unexpected Arabic-Indic digit in '$enTimeAgain'", hasArabicIndicDigit(enTimeAgain))

        job.cancel()
    }
}
