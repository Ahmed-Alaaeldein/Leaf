package com.example.workouts.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.muscle3d.domain.Muscle3dMeshMap
import com.example.muscle3d.domain.Muscle3dMeshMapProvider
import com.example.muscle3d.domain.Muscle3dMeshMapResult
import com.example.muscle3d.domain.SubmuscleConfidence
import com.example.muscle3d.domain.SubmuscleExerciseKind
import com.example.muscle3d.domain.SubmuscleExerciseMapping
import com.example.muscle3d.domain.SubmuscleGroup
import com.example.muscle3d.domain.SubmuscleMap
import com.example.muscle3d.domain.SubmuscleMapProvider
import com.example.muscle3d.domain.SubmuscleMapResult
import com.example.workouts.domain.MuscleRegion
import com.example.settings.data.AppSettings
import com.example.settings.data.MuscleMappingMode
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.TrackerEnergyMode
import com.example.settings.data.WorkoutsTabMode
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DetailRoleVmJvmTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeSettings(initialMappingMode: MuscleMappingMode) : AppSettings {
        private val _mappingMode = MutableStateFlow(initialMappingMode)
        override val muscleMappingMode: StateFlow<MuscleMappingMode> = _mappingMode
        override fun setMuscleMappingMode(mode: MuscleMappingMode) {
            _mappingMode.value = mode
        }

        override val trackerEnergyEnabled: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setTrackerEnergyEnabled(enabled: Boolean) {}
        override val trackerEnergyMode: StateFlow<TrackerEnergyMode> = MutableStateFlow(TrackerEnergyMode.EXTRA_ROOM)
        override fun setTrackerEnergyMode(mode: TrackerEnergyMode) {}
        override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) {}
        override val profileSettings: StateFlow<ProfileSettings> = MutableStateFlow(ProfileSettings())
        override fun updateProfileSettings(settings: ProfileSettings) {}
        override val profileSaved: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setProfileSaved(saved: Boolean) {}
        override val firstRunDone: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setFirstRunDone(done: Boolean) {}
        override fun isFirstRunDoneSync(): Boolean = true
        override val calorieTargetKcal: StateFlow<Double?> = MutableStateFlow(2000.0)
        override fun setCalorieTargetKcal(target: Double?) {}
        override val energyMigrationPromptDone: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setEnergyMigrationPromptDone(done: Boolean) {}
        override val foodSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
        override fun setFoodSourceFilter(source: String) {}
        override val exerciseSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
        override fun setExerciseSourceFilter(source: String) {}
        override val workoutsTabMode: StateFlow<WorkoutsTabMode> = MutableStateFlow(WorkoutsTabMode.LIBRARY)
        override fun setWorkoutsTabMode(mode: WorkoutsTabMode) {}
        override val muscleMapCollapsed: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setMuscleMapCollapsed(collapsed: Boolean) {}
        override val onlineBarcodeLookupEnabled: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) {}
    }

    private class FakeExerciseRepo(private val targetKey: String) : ExerciseRepository {
        override fun getExercisesFiltered(
            query: String,
            source: String,
            muscle: String,
            equipment: String,
            regionMuscles: List<String>,
            includeSecondary: Boolean
        ): Flow<List<ExerciseListItem>> = emptyFlow()

        override fun getSourceCounts(): Flow<List<SourceFilterOption>> = emptyFlow()
        override suspend fun getSourceCountsList(): List<SourceFilterOption> = emptyList()
        override fun getPrimaryMuscleCounts(source: String): Flow<List<FilterOption>> = emptyFlow()
        override fun getEquipmentCounts(source: String): Flow<List<FilterOption>> = emptyFlow()
        override suspend fun getExerciseByKey(key: String): ExerciseRecordEntity? =
            if (key == targetKey) {
                ExerciseRecordEntity(
                    key = key,
                    source = "GIFSET",
                    sourceId = "1",
                    name = "Doorway Chest Stretch",
                    nameSearch = "doorway chest stretch",
                    equipment = "body weight",
                    equipmentRaw = null,
                    category = "stretching",
                    level = "beginner",
                    bodyPart = "chest",
                    force = null,
                    mechanic = null,
                    instructions = "",
                    mediaType = "GIF"
                )
            } else {
                null
            }

        override suspend fun getMusclesForExercise(key: String): List<ExerciseMuscleEntity> =
            listOf(ExerciseMuscleEntity(key, "chest", "PRIMARY"))

        override suspend fun getMediaForExercise(key: String): List<ExerciseMediaEntity> = emptyList()
        override suspend fun getPackMeta(source: String): ExercisePackMetaEntity? = null
        override suspend fun getExerciseCount(): Int = 1
        override suspend fun importAllPacks(): List<ImportReport> = emptyList()
    }

    private fun sampleMap(): SubmuscleMap = SubmuscleMap(
        version = 1,
        scope = "test",
        note = "test",
        groups = mapOf(
            "PEC_CLAV" to SubmuscleGroup("PEC_CLAV", "Upper Chest", listOf("Pec.l")),
            "RECTUS_ABDOMINIS" to SubmuscleGroup("RECTUS_ABDOMINIS", "Abs", listOf("Abs.l")),
            "OBLIQUES_ABD" to SubmuscleGroup("OBLIQUES_ABD", "Obliques", listOf("Oblique.l"))
        ),
        exercises = mapOf(
            "GIFSET:stretch_med" to SubmuscleExerciseMapping(
                key = "GIFSET:stretch_med",
                primaryGroupIds = listOf("PEC_CLAV"),
                secondaryGroupIds = emptyList(),
                confidence = SubmuscleConfidence.MEDIUM,
                kind = SubmuscleExerciseKind.STRETCH,
                stabiliserGroupIds = listOf("RECTUS_ABDOMINIS")
            ),
            "GIFSET:normal_low" to SubmuscleExerciseMapping(
                key = "GIFSET:normal_low",
                primaryGroupIds = listOf("PEC_CLAV"),
                secondaryGroupIds = listOf("OBLIQUES_ABD"),
                confidence = SubmuscleConfidence.LOW,
                kind = SubmuscleExerciseKind.NORMAL,
                stabiliserGroupIds = listOf("PEC_CLAV", "OBLIQUES_ABD", "RECTUS_ABDOMINIS")
            )
        )
    )

    private fun mapProvider(map: SubmuscleMap = sampleMap()) = object : SubmuscleMapProvider {
        override suspend fun getSubmuscleMap(): SubmuscleMapResult = SubmuscleMapResult.Success(map)
    }

    private fun sampleMeshMap(): Muscle3dMeshMap = Muscle3dMeshMap(
        version = 1,
        model = "test.glb",
        source = "test",
        note = "",
        regionToMeshes = mapOf(
            MuscleRegion.CHEST to listOf("Pec.l"),
            MuscleRegion.ABS to listOf("Abs.l", "Oblique.l")
        ),
        meshToRegion = mapOf(
            "Pec.l" to MuscleRegion.CHEST,
            "Abs.l" to MuscleRegion.ABS,
            "Oblique.l" to MuscleRegion.ABS
        ),
        unmappedNames = emptyList()
    )

    private fun meshMapProvider(meshMap: Muscle3dMeshMap = sampleMeshMap()) = object : Muscle3dMeshMapProvider {
        override suspend fun getMeshMap(): Muscle3dMeshMapResult = Muscle3dMeshMapResult.Success(meshMap)
    }

    @Test
    fun vmAppliesStretchAndConfidenceInGroupsMode() = runTest(testDispatcher) {
        val vm = ExerciseDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("key" to "GIFSET:stretch_med")),
            exerciseRepository = FakeExerciseRepo("GIFSET:stretch_med"),
            appSettings = FakeSettings(MuscleMappingMode.GROUPS),
            ioDispatcher = testDispatcher,
            submuscleMapProvider = mapProvider()
        )
        val success = vm.uiState.first { it is ExerciseDetailUiState.Success } as ExerciseDetailUiState.Success
        assertEquals(MuscleMappingMode.GROUPS, success.muscleMappingMode)
        assertNull(success.submuscleMap)
        assertTrue(success.isStretchExercise)
        assertEquals(SubmuscleConfidence.MEDIUM, success.muscleMapConfidence)
        vm.viewModelScope.cancel()
    }

    @Test
    fun vmAppliesStretchAndConfidenceInDetailedMode() = runTest(testDispatcher) {
        val vm = ExerciseDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("key" to "GIFSET:normal_low")),
            exerciseRepository = FakeExerciseRepo("GIFSET:normal_low"),
            appSettings = FakeSettings(MuscleMappingMode.DETAILED),
            ioDispatcher = testDispatcher,
            submuscleMapProvider = mapProvider()
        )
        val success = vm.uiState.first { it is ExerciseDetailUiState.Success } as ExerciseDetailUiState.Success
        assertEquals(MuscleMappingMode.DETAILED, success.muscleMappingMode)
        assertFalse(success.isStretchExercise)
        assertEquals(SubmuscleConfidence.LOW, success.muscleMapConfidence)
        assertEquals(1, success.detailedPrimaryGroups.size)
        vm.viewModelScope.cancel()
    }

    @Test
    fun vmDefaultsWhenExerciseNotInSubmuscleMap() = runTest(testDispatcher) {
        val vm = ExerciseDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("key" to "GIFSET:unmapped")),
            exerciseRepository = FakeExerciseRepo("GIFSET:unmapped"),
            appSettings = FakeSettings(MuscleMappingMode.GROUPS),
            ioDispatcher = testDispatcher,
            submuscleMapProvider = mapProvider()
        )
        val success = vm.uiState.first { it is ExerciseDetailUiState.Success } as ExerciseDetailUiState.Success
        assertFalse(success.isStretchExercise)
        assertEquals(SubmuscleConfidence.HIGH, success.muscleMapConfidence)
        vm.viewModelScope.cancel()
    }

    @Test
    fun vmDefaultsWhenSubmuscleMapProviderNull() = runTest(testDispatcher) {
        val vm = ExerciseDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("key" to "GIFSET:stretch_med")),
            exerciseRepository = FakeExerciseRepo("GIFSET:stretch_med"),
            appSettings = FakeSettings(MuscleMappingMode.GROUPS),
            ioDispatcher = testDispatcher,
            submuscleMapProvider = null
        )
        val success = vm.uiState.first { it is ExerciseDetailUiState.Success } as ExerciseDetailUiState.Success
        assertFalse(success.isStretchExercise)
        assertEquals(SubmuscleConfidence.HIGH, success.muscleMapConfidence)
        vm.viewModelScope.cancel()
    }

    @Test
    fun vmStabiliserEmptyWhenMeshMapNull() = runTest(testDispatcher) {
        val vm = ExerciseDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("key" to "GIFSET:normal_low")),
            exerciseRepository = FakeExerciseRepo("GIFSET:normal_low"),
            appSettings = FakeSettings(MuscleMappingMode.GROUPS),
            meshMapProvider = null,
            ioDispatcher = testDispatcher,
            submuscleMapProvider = mapProvider()
        )
        val success = vm.uiState.first { it is ExerciseDetailUiState.Success } as ExerciseDetailUiState.Success
        assertTrue(success.stabiliserRegions.isEmpty())
        vm.viewModelScope.cancel()
    }

    @Test
    fun vmStabiliserPopulatedWhenMeshMapPresent() = runTest(testDispatcher) {
        val vm = ExerciseDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("key" to "GIFSET:normal_low")),
            exerciseRepository = FakeExerciseRepo("GIFSET:normal_low"),
            appSettings = FakeSettings(MuscleMappingMode.GROUPS),
            meshMapProvider = meshMapProvider(),
            ioDispatcher = testDispatcher,
            submuscleMapProvider = mapProvider()
        )
        val success = vm.uiState.first { it is ExerciseDetailUiState.Success } as ExerciseDetailUiState.Success
        assertEquals(setOf(MuscleRegion.ABS), success.stabiliserRegions)
        vm.viewModelScope.cancel()
    }

    @Test
    fun vmStretchIgnoresStabilisersInVm() = runTest(testDispatcher) {
        val vm = ExerciseDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("key" to "GIFSET:stretch_med")),
            exerciseRepository = FakeExerciseRepo("GIFSET:stretch_med"),
            appSettings = FakeSettings(MuscleMappingMode.DETAILED),
            meshMapProvider = meshMapProvider(),
            ioDispatcher = testDispatcher,
            submuscleMapProvider = mapProvider()
        )
        val success = vm.uiState.first { it is ExerciseDetailUiState.Success } as ExerciseDetailUiState.Success
        assertTrue(success.isStretchExercise)
        assertTrue(success.stabiliserRegions.isEmpty())
        assertTrue(success.detailedStabiliserGroups.isEmpty())
        assertTrue(success.detailedStabiliserMeshes.isEmpty())
        vm.viewModelScope.cancel()
    }

    @Test
    fun vmDetailedStabilisersExcludeOverlap() = runTest(testDispatcher) {
        val vm = ExerciseDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("key" to "GIFSET:normal_low")),
            exerciseRepository = FakeExerciseRepo("GIFSET:normal_low"),
            appSettings = FakeSettings(MuscleMappingMode.DETAILED),
            meshMapProvider = meshMapProvider(),
            ioDispatcher = testDispatcher,
            submuscleMapProvider = mapProvider()
        )
        val success = vm.uiState.first { it is ExerciseDetailUiState.Success } as ExerciseDetailUiState.Success
        assertEquals(listOf("RECTUS_ABDOMINIS"), success.detailedStabiliserGroups.map { it.id })
        assertEquals(setOf("Abs.l"), success.detailedStabiliserMeshes)
        vm.viewModelScope.cancel()
    }
}
