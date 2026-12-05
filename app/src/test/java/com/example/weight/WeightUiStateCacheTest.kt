package com.example.weight

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.example.settings.data.ProfileSettings
import com.example.settings.domain.WeightUnit
import com.example.weight.data.WeightEntryEntity
import com.example.weight.domain.SmoothedWeightPoint
import com.example.weight.domain.WeightChartRange
import com.example.weight.domain.WeightChartSummary
import com.example.weight.domain.WeightInputError
import com.example.weight.domain.WeightPoint
import com.example.weight.domain.WeightTrendCalculator
import com.example.weight.domain.WeightTrendComputer
import com.example.weight.ui.WeightLogViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class WeightUiStateCacheTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val fixedToday = LocalDate.of(2026, 11, 20)
    private val fixedClock: Clock = Clock.fixed(
        fixedToday.atStartOfDay(ZoneOffset.UTC).toInstant(),
        ZoneOffset.UTC
    )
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
        repo: FakeWeightRepository,
        settings: FakeWeightAppSettings,
        calculator: WeightTrendComputer
    ): WeightLogViewModel {
        @Suppress("UNCHECKED_CAST")
        val factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return WeightLogViewModel(repo, settings, fixedClock, calculator) as T
            }
        }
        return ViewModelProvider(viewModelStore, factory)[WeightLogViewModel::class.java]
    }

    @Test
    fun `form edits do not recompute trend or summary`() = runTest(testDispatcher) {
        val today = fixedToday.toEpochDay()
        val repo = FakeWeightRepository(
            listOf(
                WeightEntryEntity(id = 1L, date = today - 20L, weightKg = 76.0),
                WeightEntryEntity(id = 2L, date = today - 5L, weightKg = 75.2),
                WeightEntryEntity(id = 3L, date = today, weightKg = 74.8)
            )
        )
        val settings = FakeWeightAppSettings(ProfileSettings(weightUnit = WeightUnit.KG))
        val counter = CountingWeightTrendComputer()
        val vm = createViewModel(repo, settings, counter)

        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        assertEquals(1, counter.movingAverageCalls)
        assertEquals(1, counter.filterCalls)
        assertEquals(1, counter.summaryCalls)

        vm.onWeightInputChanged("7")
        vm.onWeightInputChanged("74")
        vm.onWeightInputChanged("74.6")
        vm.onNoteInputChanged("morning fasted")
        vm.onDateSelected(today - 1L)
        vm.startEditing(repo.currentEntries().first())
        vm.cancelEditing()

        assertEquals(1, counter.movingAverageCalls)
        assertEquals(1, counter.filterCalls)
        assertEquals(1, counter.summaryCalls)
        assertEquals("", vm.uiState.value.weightInput)

        collectJob.cancel()
    }

    @Test
    fun `range and entry changes recompute trend once`() = runTest(testDispatcher) {
        val today = fixedToday.toEpochDay()
        val repo = FakeWeightRepository(
            listOf(
                WeightEntryEntity(id = 1L, date = today - 40L, weightKg = 77.0),
                WeightEntryEntity(id = 2L, date = today, weightKg = 75.0)
            )
        )
        val settings = FakeWeightAppSettings(ProfileSettings(weightUnit = WeightUnit.KG))
        val counter = CountingWeightTrendComputer()
        val vm = createViewModel(repo, settings, counter)

        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        assertEquals(1, counter.movingAverageCalls)
        assertEquals(1, vm.uiState.value.visibleChartPoints.size)

        vm.onRangeSelected(WeightChartRange.ALL)
        assertEquals(2, counter.movingAverageCalls)
        assertEquals(2, counter.filterCalls)
        assertEquals(2, counter.summaryCalls)
        assertEquals(2, vm.uiState.value.visibleChartPoints.size)

        vm.onDateSelected(today - 1L)
        vm.onWeightInputChanged("74.5")
        assertEquals(2, counter.movingAverageCalls)

        vm.saveEntry()
        assertEquals(3, counter.movingAverageCalls)
        assertEquals(3, vm.uiState.value.historyEntries.size)

        collectJob.cancel()
    }

    @Test
    fun `invalid weight shows error without trend run`() = runTest(testDispatcher) {
        val today = fixedToday.toEpochDay()
        val repo = FakeWeightRepository(
            listOf(WeightEntryEntity(id = 1L, date = today - 1L, weightKg = 75.0))
        )
        val settings = FakeWeightAppSettings(ProfileSettings(weightUnit = WeightUnit.KG))
        val counter = CountingWeightTrendComputer()
        val vm = createViewModel(repo, settings, counter)

        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        assertEquals(1, counter.movingAverageCalls)

        vm.onWeightInputChanged("NaN")
        vm.saveEntry()
        assertEquals(WeightInputError.INVALID_NUMBER, vm.uiState.value.weightError)
        assertEquals(1, counter.movingAverageCalls)

        vm.onWeightInputChanged("74.5")
        assertNull(vm.uiState.value.weightError)
        assertEquals(1, counter.movingAverageCalls)

        collectJob.cancel()
    }

    private class CountingWeightTrendComputer : WeightTrendComputer {
        var movingAverageCalls = 0
        var filterCalls = 0
        var summaryCalls = 0

        override fun calculate7DayMovingAverage(entries: List<WeightPoint>): List<SmoothedWeightPoint> {
            movingAverageCalls++
            return WeightTrendCalculator.calculate7DayMovingAverage(entries)
        }

        override fun filterSmoothedPointsForRange(
            allSmoothedPoints: List<SmoothedWeightPoint>,
            range: WeightChartRange,
            todayEpochDay: Long
        ): List<SmoothedWeightPoint> {
            filterCalls++
            return WeightTrendCalculator.filterSmoothedPointsForRange(
                allSmoothedPoints = allSmoothedPoints,
                range = range,
                todayEpochDay = todayEpochDay
            )
        }

        override fun computeChartSummary(points: List<SmoothedWeightPoint>): WeightChartSummary? {
            summaryCalls++
            return WeightTrendCalculator.computeChartSummary(points)
        }
    }
}
