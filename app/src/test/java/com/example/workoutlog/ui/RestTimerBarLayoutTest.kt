package com.example.workoutlog.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import com.example.settings.data.AppSettings
import com.example.settings.data.MuscleMapDisplayMode
import com.example.settings.data.MuscleMappingMode
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import com.example.ui.theme.WorkoutFitnessTheme
import com.example.workoutlog.data.PreviousSessionSummary
import com.example.workoutlog.data.WorkoutExerciseEntity
import com.example.workoutlog.data.WorkoutExerciseWithSets
import com.example.workoutlog.data.WorkoutLogRepository
import com.example.workoutlog.data.WorkoutSessionEntity
import com.example.workoutlog.data.WorkoutSessionWithExercises
import com.example.workoutlog.data.WorkoutSetEntity
import com.example.workoutlog.timer.RestTimerController
import com.example.workoutlog.timer.RestTimerState
import com.example.workoutlog.timer.RestTimerUiSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RestTimerBarLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()

    private class StaticRestTimerController(initialSnapshot: RestTimerUiSnapshot) : RestTimerController {
        private val snapshotFlow = MutableStateFlow(initialSnapshot)
        override val state: StateFlow<RestTimerState> = MutableStateFlow(RestTimerState.Idle)
        override fun start(seconds: Int?) = Unit
        override fun addSeconds(deltaSeconds: Int, allowVibrate: Boolean) = Unit
        override fun stop() = Unit
        override fun dismissFinished() = Unit
        override fun syncExpired(allowVibrate: Boolean): RestTimerState = state.value
        override fun observeCountdown(
            isResumed: () -> Boolean,
            tickMillis: Long
        ): Flow<RestTimerUiSnapshot> = snapshotFlow
    }

    private class StubSettings : AppSettings {
        override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) = Unit
        override val profileSettings: StateFlow<ProfileSettings> = MutableStateFlow(ProfileSettings())
        override fun updateProfileSettings(settings: ProfileSettings) = Unit
        override val profileSaved: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setProfileSaved(saved: Boolean) = Unit
        override val firstRunDone: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setFirstRunDone(done: Boolean) = Unit
        override fun isFirstRunDoneSync(): Boolean = false
        override val calorieTargetKcal: StateFlow<Double?> = MutableStateFlow(null)
        override fun setCalorieTargetKcal(target: Double?) = Unit
        override val energyMigrationPromptDone: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setEnergyMigrationPromptDone(done: Boolean) = Unit
        override val foodSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
        override fun setFoodSourceFilter(source: String) = Unit
        override val exerciseSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
        override fun setExerciseSourceFilter(source: String) = Unit
        override val workoutsTabMode: StateFlow<WorkoutsTabMode> = MutableStateFlow(WorkoutsTabMode.WORKOUT)
        override fun setWorkoutsTabMode(mode: WorkoutsTabMode) = Unit
        override val muscleMapCollapsed: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setMuscleMapCollapsed(collapsed: Boolean) = Unit
        override val muscleMapDisplayMode: StateFlow<MuscleMapDisplayMode> = MutableStateFlow(MuscleMapDisplayMode.MODE_2D)
        override fun setMuscleMapDisplayMode(mode: MuscleMapDisplayMode) = Unit
        override val onlineBarcodeLookupEnabled: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) = Unit
        override val muscleMappingMode: StateFlow<MuscleMappingMode> = MutableStateFlow(MuscleMappingMode.GROUPS)
        override fun setMuscleMappingMode(mode: MuscleMappingMode) = Unit
    }

    private class FakeSessionRepo(epochDay: Long) : WorkoutLogRepository {
        private val session = WorkoutSessionWithExercises(
            session = WorkoutSessionEntity(id = 1L, date = epochDay),
            exercises = listOf(
                WorkoutExerciseWithSets(
                    exercise = WorkoutExerciseEntity(
                        id = 1L,
                        sessionId = 1L,
                        exerciseKey = "bench",
                        exerciseName = "Bench Press",
                        position = 0
                    ),
                    sets = listOf(
                        WorkoutSetEntity(
                            id = 10L,
                            workoutExerciseId = 1L,
                            position = 0,
                            weightKg = 60.0,
                            reps = 8
                        )
                    )
                )
            )
        )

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
        ): Long? = 1L
        override suspend fun updateExercisePlan(
            exerciseId: Long,
            planSets: Int?,
            planReps: Int?,
            planWeightKg: Double?,
            planDurationSeconds: Int?
        ) = Unit
        override suspend fun deleteExercise(exerciseId: Long) = Unit
        override suspend fun addSet(exerciseId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?): Long = 11L
        override suspend fun editSet(setId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?) = Unit
        override suspend fun deleteSet(setId: Long) = Unit
        override suspend fun setSessionNote(sessionId: Long, note: String?) = Unit
        override suspend fun setExerciseNote(exerciseId: Long, note: String?) = Unit
        override suspend fun deleteWorkout(date: Long) = Unit
        override suspend fun findPreviousSessionSets(exerciseKey: String, beforeDate: Long): PreviousSessionSummary? = null
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun mountBar(
        snapshot: RestTimerUiSnapshot,
        widthDp: Dp,
        heightDp: Dp,
        fontScale: Float
    ) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale)
            ) {
                WorkoutFitnessTheme {
                    Box(modifier = Modifier.width(widthDp).height(heightDp)) {
                        RestTimerBar(
                            snapshot = snapshot,
                            onAdjustSeconds = {},
                            onSkip = {},
                            onDismiss = {}
                        )
                    }
                }
            }
        }
    }

    private fun assertRunningBarFits(widthDp: Dp, heightDp: Dp, fontScale: Float) {
        mountBar(RestTimerUiSnapshot.Running(90, 90), widthDp, heightDp, fontScale)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rest_timer_bar").assertIsDisplayed()
        composeRule.onNodeWithText("1:30").assertIsDisplayed()
        composeRule.onNodeWithTag("rest_timer_minus_15").assertIsDisplayed()
        composeRule.onNodeWithTag("rest_timer_plus_15").assertIsDisplayed()
        composeRule.onNodeWithTag("rest_timer_skip").assertIsDisplayed()

        val maxRight = widthDp + 1.dp
        for (tag in listOf("rest_timer_bar", "rest_timer_minus_15", "rest_timer_plus_15", "rest_timer_skip")) {
            val bounds = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertTrue("$tag right clipped at $widthDp/$fontScale: $bounds", bounds.right <= maxRight)
            assertTrue("$tag left clipped at $widthDp/$fontScale: $bounds", bounds.left >= (-1).dp)
            assertTrue("$tag height collapsed: $bounds", bounds.bottom > bounds.top)
        }
    }

    private fun assertFinishedBarFits(widthDp: Dp, heightDp: Dp, fontScale: Float) {
        mountBar(RestTimerUiSnapshot.Finished, widthDp, heightDp, fontScale)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rest_timer_bar").assertIsDisplayed()
        composeRule.onNodeWithText("Rest over").assertIsDisplayed()
        composeRule.onNodeWithTag("rest_timer_dismiss").assertIsDisplayed()

        val bounds = composeRule.onNodeWithTag("rest_timer_dismiss").getUnclippedBoundsInRoot()
        assertTrue("dismiss clipped at $widthDp/$fontScale: $bounds", bounds.right <= widthDp + 1.dp)
        assertTrue("dismiss collapsed at $widthDp/$fontScale: $bounds", bounds.bottom > bounds.top)
    }

    @Test
    fun runningBarFits320x640Scale1() {
        assertRunningBarFits(320.dp, 640.dp, 1.0f)
    }

    @Test
    fun runningBarFits320x640Scale2() {
        assertRunningBarFits(320.dp, 640.dp, 2.0f)
    }

    @Test
    fun runningBarFits640x320Scale1() {
        assertRunningBarFits(640.dp, 320.dp, 1.0f)
    }

    @Test
    fun runningBarFits640x320Scale2() {
        assertRunningBarFits(640.dp, 320.dp, 2.0f)
    }

    @Test
    fun finishedBarFits320x640Scale1() {
        assertFinishedBarFits(320.dp, 640.dp, 1.0f)
    }

    @Test
    fun finishedBarFits320x640Scale2() {
        assertFinishedBarFits(320.dp, 640.dp, 2.0f)
    }

    @Test
    fun finishedBarFits640x320Scale1() {
        assertFinishedBarFits(640.dp, 320.dp, 1.0f)
    }

    @Test
    fun finishedBarFits640x320Scale2() {
        assertFinishedBarFits(640.dp, 320.dp, 2.0f)
    }

    @Test
    fun runningBarDoesNotOverlapWorkoutList() {
        val epochDay = 20_000L
        val vm = WorkoutViewModel(
            savedStateHandle = SavedStateHandle(mapOf("epochDay" to epochDay)),
            workoutLogRepository = FakeSessionRepo(epochDay),
            appSettings = StubSettings(),
            routineRepository = null,
            restTimer = StaticRestTimerController(RestTimerUiSnapshot.Running(90, 90))
        )
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2.0f)) {
                WorkoutFitnessTheme {
                    Box(modifier = Modifier.width(320.dp).height(640.dp)) {
                        WorkoutScreen(
                            viewModel = vm,
                            onNavigateToLibrary = {},
                            onAddExercise = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("workout_add_exercise_bottom"))
        composeRule.waitForIdle()
        val lastRowBounds = composeRule.onNodeWithTag("workout_add_exercise_bottom")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val barBounds = composeRule.onNodeWithTag("rest_timer_bar")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        assertTrue("List bottom ($lastRowBounds) overlaps bar ($barBounds)", lastRowBounds.bottom <= barBounds.top + 1.dp)
    }

    @Test
    fun workoutHeaderTimerButtonFitsNarrowWidth() {
        val epochDay = 20_000L
        val vm = WorkoutViewModel(
            savedStateHandle = SavedStateHandle(mapOf("epochDay" to epochDay)),
            workoutLogRepository = FakeSessionRepo(epochDay),
            appSettings = StubSettings(),
            routineRepository = null,
            restTimer = StaticRestTimerController(RestTimerUiSnapshot.Idle)
        )
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2.0f)) {
                WorkoutFitnessTheme {
                    Box(modifier = Modifier.width(320.dp).height(640.dp)) {
                        WorkoutScreen(
                            viewModel = vm,
                            onNavigateToLibrary = {},
                            onAddExercise = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workout_start_rest_timer")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        val prevBounds = composeRule.onNodeWithTag("workout_prev_day")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val dateBounds = composeRule.onNodeWithText(vm.uiState.value.formattedDate)
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val timerBounds = composeRule.onNodeWithTag("workout_start_rest_timer")
            .getUnclippedBoundsInRoot()
        val nextBounds = composeRule.onNodeWithTag("workout_next_day")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()

        val headerItems = listOf(
            "workout_prev_day" to prevBounds,
            "workout_date_column" to dateBounds,
            "workout_start_rest_timer" to timerBounds,
            "workout_next_day" to nextBounds
        )
        for ((name, b) in headerItems) {
            assertTrue("$name left < 0 at 320dp: $b", b.left >= 0.dp)
            assertTrue("$name right > 320dp at 320dp: $b", b.right <= 320.dp)
            assertTrue("$name collapsed: $b", b.bottom > b.top)
        }
        for (i in headerItems.indices) {
            for (j in i + 1 until headerItems.size) {
                val (n1, b1) = headerItems[i]
                val (n2, b2) = headerItems[j]
                val separated = b1.right <= b2.left || b2.right <= b1.left ||
                    b1.bottom <= b2.top || b2.bottom <= b1.top
                assertTrue("Header overlap between $n1 ($b1) and $n2 ($b2)", separated)
            }
        }
    }
}
