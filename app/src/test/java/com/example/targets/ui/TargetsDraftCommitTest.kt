package com.example.targets.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.example.settings.data.ProfileSettings
import com.example.settings.domain.Sex
import com.example.targets.data.NutrientTargetsRepository
import com.example.targets.data.ReferenceValuesRepository
import com.example.targets.domain.MacroMode
import com.example.targets.domain.MacroTargetSettings
import com.example.targets.domain.MacroType
import com.example.targets.domain.NutrientCatalogItem
import com.example.targets.domain.NutrientTargetSetting
import com.example.targets.domain.ReferenceValuesData
import com.example.targets.domain.TargetStorageData
import com.example.weight.FakeWeightAppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TargetsDraftCommitTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var viewModelStore: ViewModelStore

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModelStore = ViewModelStore()
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        repo: CountingTargetsRepository = CountingTargetsRepository(),
        calorieTarget: Double = 2000.0
    ): Pair<TargetsViewModel, CountingTargetsRepository> {
        val appSettings = FakeWeightAppSettings(
            ProfileSettings(sex = Sex.MALE, ageYears = 30, heightCm = 180.0, weightKg = 75.0)
        ).apply {
            setProfileSaved(true)
            setCalorieTargetKcal(calorieTarget)
        }
        @Suppress("UNCHECKED_CAST")
        val factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return TargetsViewModel(
                    appSettings = appSettings,
                    referenceValuesRepository = FakeRefRepo(),
                    nutrientTargetsRepository = repo
                ) as T
            }
        }
        val vm = ViewModelProvider(viewModelStore, factory)[TargetsViewModel::class.java]
        return vm to repo
    }

    @Test
    fun `typing nutrient target skips repo save`() = runTest(testDispatcher) {
        val (vm, repo) = createViewModel()
        val job = backgroundScope.launch { vm.uiState.collect {} }

        vm.onTargetValueChanged("vitamin_c_mg", "9")
        vm.onTargetValueChanged("vitamin_c_mg", "95")
        vm.onTargetValueChanged("vitamin_c_mg", "95.5")
        vm.onMaxValueChanged("vitamin_c_mg", "1500")

        assertEquals(0, repo.saveCalls)
        val row = vm.uiState.value.nutrientRows.first { it.item.key == "vitamin_c_mg" }
        assertEquals(95.5, row.setting.target!!, 0.0001)
        assertEquals(1500.0, row.setting.max!!, 0.0001)

        job.cancel()
    }

    @Test
    fun `nutrient target commits on done and focus loss`() = runTest(testDispatcher) {
        val (vm, repo) = createViewModel()

        vm.onTargetValueChanged("vitamin_c_mg", "12")
        vm.onTargetValueChanged("vitamin_c_mg", "120")
        assertEquals(0, repo.saveCalls)

        // IME Done commits once; immediate focus loss after Done does not double-save
        vm.commitPendingEdits()
        vm.commitPendingEdits()

        assertEquals(1, repo.saveCalls)
        assertEquals(120.0, repo.currentData.nutrients["vitamin_c_mg"]?.target!!, 0.0001)
    }

    @Test
    fun `macro typing shows warnings without repo save`() = runTest(testDispatcher) {
        val (vm, repo) = createViewModel()
        val job = backgroundScope.launch { vm.uiState.collect {} }

        vm.onFatValueChanged("5")
        vm.onFatValueChanged("55")

        assertEquals(0, repo.saveCalls)
        val macroResult = vm.uiState.value.macroResult!!
        assertTrue(
            macroResult.amdrWarnings.any { it.macro == MacroType.FAT && !it.isBelow }
        )

        vm.commitPendingEdits()
        assertEquals(1, repo.saveCalls)
        assertEquals(55.0, repo.currentData.macro.fatPercent, 0.0001)

        job.cancel()
    }

    @Test
    fun `pending edits commit on screen leave and clear`() = runTest(testDispatcher) {
        val (vm, repo) = createViewModel()

        vm.onTargetValueChanged("fiber_g", "3")
        vm.onTargetValueChanged("fiber_g", "38")
        assertEquals(0, repo.saveCalls)

        // Screen leave triggers commitPendingEdits()
        vm.commitPendingEdits()
        assertEquals(1, repo.saveCalls)
        assertEquals(38.0, repo.currentData.nutrients["fiber_g"]?.target!!, 0.0001)

        // Another edit left uncommitted until ViewModelStore.clear() invokes onCleared()
        vm.onMaxValueChanged("sodium_mg", "2300")
        assertEquals(1, repo.saveCalls)

        viewModelStore.clear()
        assertEquals(2, repo.saveCalls)
        assertEquals(2300.0, repo.currentData.nutrients["sodium_mg"]?.max!!, 0.0001)
        assertEquals(38.0, repo.currentData.nutrients["fiber_g"]?.target!!, 0.0001)
    }

    @Test
    fun `discrete action keeps typed draft value`() = runTest(testDispatcher) {
        val (vm, repo) = createViewModel(calorieTarget = 2000.0)

        vm.onTargetValueChanged("fiber_g", "42")
        vm.onVisibleToggled("fiber_g")
        assertEquals(42.0, repo.currentData.nutrients["fiber_g"]?.target!!, 0.0001)

        vm.onFatValueChanged("40")
        vm.setMacroMode(MacroMode.GRAMS)
        assertEquals(MacroMode.GRAMS, repo.currentData.macro.mode)
        // 40% of 2000 kcal = 800 kcal / 9 = 88.888... g
        assertEquals(800.0 / 9.0, repo.currentData.macro.gramsModeValues.fatG, 0.01)
    }

    private class FakeRefRepo : ReferenceValuesRepository {
        override fun getReferenceValues(): ReferenceValuesData = ReferenceValuesData()
        override fun isReferenceDataAvailable(): Boolean = true
        override fun getNutrientCatalog(): List<NutrientCatalogItem> = listOf(
            NutrientCatalogItem("fiber_g", "Fiber", "g", "Carbohydrates", true, 1),
            NutrientCatalogItem("vitamin_c_mg", "Vitamin C", "mg", "Vitamins", true, 2),
            NutrientCatalogItem("sodium_mg", "Sodium", "mg", "Minerals", true, 3)
        )
    }

    private class CountingTargetsRepository : NutrientTargetsRepository {
        private val _data = MutableStateFlow(TargetStorageData())
        override val targetStorageData: StateFlow<TargetStorageData> = _data.asStateFlow()
        val currentData: TargetStorageData get() = _data.value
        var saveCalls = 0
            private set

        override fun saveTargetStorageData(data: TargetStorageData) {
            saveCalls++
            _data.value = data
        }

        override fun updateNutrientTarget(
            key: String,
            update: (NutrientTargetSetting) -> NutrientTargetSetting
        ) {
            val cur = _data.value
            val existing = cur.nutrients[key] ?: NutrientTargetSetting(key = key)
            val newMap = cur.nutrients.toMutableMap().apply { put(key, update(existing)) }
            saveTargetStorageData(cur.copy(nutrients = newMap))
        }

        override fun updateMacroSettings(settings: MacroTargetSettings) {
            saveTargetStorageData(_data.value.copy(macro = settings))
        }

        override fun updateHighlightedNutrients(keys: List<String>) {
            saveTargetStorageData(_data.value.copy(highlighted = keys.take(8)))
        }

        override fun resetAllTargetsToDefaults() {
            saveTargetStorageData(TargetStorageData())
        }
    }
}
