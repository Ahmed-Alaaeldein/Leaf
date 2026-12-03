package com.example.workoutlog.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.TrackerEnergyMode
import com.example.settings.data.WorkoutsTabMode
import com.example.settings.domain.ActivityLevel
import com.example.settings.domain.Sex
import com.example.settings.domain.WeightUnit
import com.example.ui.theme.WorkoutFitnessTheme
import com.example.workoutlog.data.LoggedExerciseSetHistory
import com.example.workoutlog.data.PreviousSessionSummary
import com.example.workoutlog.data.WorkoutExerciseEntity
import com.example.workoutlog.data.WorkoutExerciseWithSets
import com.example.workoutlog.data.WorkoutLogRepository
import com.example.workoutlog.data.WorkoutSessionEntity
import com.example.workoutlog.data.WorkoutSessionWithExercises
import com.example.workoutlog.data.WorkoutSetEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WorkoutPrBadgeLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val showContent = mutableStateOf(true)
    private var mounted = false
    private var mountedVm: WorkoutViewModel? = null
    private val epochDay = 20600L

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        showContent.value = true
        mounted = false
        mountedVm = null
    }

    @After
    fun tearDown() {
        if (mounted) {
            composeRule.runOnIdle { showContent.value = false }
            composeRule.waitForIdle()
        }
        mountedVm?.viewModelScope?.cancel()
        mountedVm = null
        Dispatchers.resetMain()
    }

    private class FakeSettings : AppSettings {
        override val trackerEnergyEnabled: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setTrackerEnergyEnabled(enabled: Boolean) {}
        override val trackerEnergyMode: StateFlow<TrackerEnergyMode> = MutableStateFlow(TrackerEnergyMode.EXTRA_ROOM)
        override fun setTrackerEnergyMode(mode: TrackerEnergyMode) {}
        override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) {}
        override val profileSettings: StateFlow<ProfileSettings> = MutableStateFlow(
            ProfileSettings(
                sex = Sex.MALE,
                ageYears = 30,
                heightCm = 175.0,
                weightKg = 75.0,
                activityLevel = ActivityLevel.NO_ACTIVITY,
                weightUnit = WeightUnit.KG
            )
        )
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

    private class FakeWorkoutLogRepo(
        private val session: WorkoutSessionWithExercises,
        private val history: List<LoggedExerciseSetHistory>
    ) : WorkoutLogRepository {
        override fun observeWorkout(date: Long): Flow<WorkoutSessionWithExercises?> = flowOf(session)
        override suspend fun getWorkout(date: Long): WorkoutSessionWithExercises? = session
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
        ) {}
        override suspend fun deleteExercise(exerciseId: Long) {}
        override suspend fun addSet(exerciseId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?): Long = 0L
        override suspend fun editSet(setId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?) {}
        override suspend fun deleteSet(setId: Long) {}
        override suspend fun setSessionNote(sessionId: Long, note: String?) {}
        override suspend fun setExerciseNote(exerciseId: Long, note: String?) {}
        override suspend fun deleteWorkout(date: Long) {}
        override suspend fun findPreviousSessionSets(exerciseKey: String, beforeDate: Long): PreviousSessionSummary? = null
        override fun observeSetHistoryForExercise(exerciseKey: String): Flow<List<LoggedExerciseSetHistory>> =
            flowOf(history.filter { it.exerciseKey == exerciseKey })
    }

    private fun mountWorkout(
        widthDp: Dp,
        heightDp: Dp,
        fontScale: Float
    ) {
        val set1 = WorkoutSetEntity(
            id = 1L,
            workoutExerciseId = 10L,
            position = 0,
            weightKg = 80.0,
            reps = 5,
            durationSeconds = null,
            createdAt = 100L
        )
        val set2 = WorkoutSetEntity(
            id = 2L,
            workoutExerciseId = 10L,
            position = 1,
            weightKg = 100.0,
            reps = 5,
            durationSeconds = null,
            createdAt = 200L
        )
        val session = WorkoutSessionWithExercises(
            session = WorkoutSessionEntity(id = 1L, date = epochDay, createdAt = 100L),
            exercises = listOf(
                WorkoutExerciseWithSets(
                    exercise = WorkoutExerciseEntity(
                        id = 10L,
                        sessionId = 1L,
                        exerciseKey = "gifset:bench",
                        exerciseName = "Bench Press",
                        position = 0
                    ),
                    sets = listOf(set1, set2)
                )
            )
        )
        val history = listOf(
            LoggedExerciseSetHistory(1L, "gifset:bench", epochDay, 80.0, 5, 0, 100L),
            LoggedExerciseSetHistory(2L, "gifset:bench", epochDay, 100.0, 5, 1, 200L)
        )
        val vm = WorkoutViewModel(
            savedStateHandle = SavedStateHandle(mapOf("epochDay" to epochDay)),
            workoutLogRepository = FakeWorkoutLogRepo(session, history),
            appSettings = FakeSettings(),
            ioDispatcher = Dispatchers.Unconfined
        )
        mountedVm = vm
        mounted = true

        composeRule.setContent {
            if (showContent.value) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    WorkoutFitnessTheme {
                        Box(modifier = Modifier.width(widthDp).height(heightDp)) {
                            WorkoutScreen(
                                viewModel = vm,
                                onNavigateToLibrary = {},
                                onAddExercise = {}
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitUntil(3_000L) {
            vm.uiState.value.exercises.firstOrNull()?.prBadges?.containsKey(2L) == true
        }
        composeRule.waitForIdle()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun prBadgePresentOnRecordBreakingSet() {
        mountWorkout(widthDp = 320.dp, heightDp = 640.dp, fontScale = 1.0f)

        val context = RuntimeEnvironment.getApplication()
        val prPrefix = context.getString(R.string.workout_pr_accessibility_desc, "")
            .trimEnd(':', ' ')
        val expectedHeaviest = context.getString(R.string.workout_pr_type_heaviest)
        val badgeLabel = context.getString(R.string.workout_pr_badge_label)

        val badgeNode = composeRule.onNodeWithTag("set_pr_badge_2", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithText(badgeLabel, useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()

        val semantics = badgeNode.fetchSemanticsNode().config
        val desc = semantics[SemanticsProperties.ContentDescription].joinToString(" ")
        assertTrue("Expected '$prPrefix' in description, got: $desc", desc.contains(prPrefix))
        assertTrue("Expected '$expectedHeaviest' in description, got: $desc", desc.contains(expectedHeaviest))
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun prBadgeAbsentOnNonRecordSet() {
        mountWorkout(widthDp = 320.dp, heightDp = 640.dp, fontScale = 1.0f)

        composeRule.onNodeWithTag("set_weight_1", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("set_pr_badge_1", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun inputFieldsWidthIdenticalWithAndWithoutBadge() {
        mountWorkout(widthDp = 320.dp, heightDp = 640.dp, fontScale = 1.0f)

        val w1Bounds = composeRule.onNodeWithTag("set_weight_1", useUnmergedTree = true)
            .performScrollTo()
            .getUnclippedBoundsInRoot()
        val w2Bounds = composeRule.onNodeWithTag("set_weight_2", useUnmergedTree = true)
            .performScrollTo()
            .getUnclippedBoundsInRoot()
        val r1Bounds = composeRule.onNodeWithTag("set_reps_1", useUnmergedTree = true)
            .performScrollTo()
            .getUnclippedBoundsInRoot()
        val r2Bounds = composeRule.onNodeWithTag("set_reps_2", useUnmergedTree = true)
            .performScrollTo()
            .getUnclippedBoundsInRoot()

        assertEquals((w1Bounds.right - w1Bounds.left).value, (w2Bounds.right - w2Bounds.left).value, 0.5f)
        assertEquals((r1Bounds.right - r1Bounds.left).value, (r2Bounds.right - r2Bounds.left).value, 0.5f)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun portrait320dpScale2WrapsWithoutClipping() {
        mountWorkout(widthDp = 320.dp, heightDp = 640.dp, fontScale = 2.0f)

        composeRule.onNodeWithTag("set_pr_badge_2", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        val badgeBounds = composeRule.onNodeWithTag("set_pr_badge_2", useUnmergedTree = true)
            .performScrollTo()
            .getUnclippedBoundsInRoot()
        assertTrue("badge right clipped at 320dp: $badgeBounds", badgeBounds.right <= 321.dp)
        assertTrue("badge left clipped at 320dp: $badgeBounds", badgeBounds.left >= (-1).dp)
        assertTrue("badge collapsed at 320dp: $badgeBounds", badgeBounds.bottom > badgeBounds.top)

        val w1Bounds = composeRule.onNodeWithTag("set_weight_1", useUnmergedTree = true)
            .performScrollTo()
            .getUnclippedBoundsInRoot()
        val w2Bounds = composeRule.onNodeWithTag("set_weight_2", useUnmergedTree = true)
            .performScrollTo()
            .getUnclippedBoundsInRoot()
        assertEquals((w1Bounds.right - w1Bounds.left).value, (w2Bounds.right - w2Bounds.left).value, 0.5f)
    }
}
