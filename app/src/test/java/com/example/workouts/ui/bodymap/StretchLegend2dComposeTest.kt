package com.example.workouts.ui.bodymap

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.R
import com.example.muscle3d.domain.SubmuscleConfidence
import com.example.settings.data.MuscleMapDisplayMode
import com.example.settings.data.ThemeMode
import com.example.ui.theme.WorkoutFitnessTheme
import com.example.workouts.domain.MuscleRegion
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w320dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StretchLegend2dComposeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun stretch2dLegendUsesDrawnSwatches() {
        val res = RuntimeEnvironment.getApplication().resources
        val stretchedLabel = res.getString(R.string.legend_stretched_muscles)
        val secondaryLabel = res.getString(R.string.legend_secondary_muscles)

        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = ThemeMode.LIGHT) {
                ExerciseMusclesFigure(
                    primaryRegions = setOf(MuscleRegion.CHEST),
                    secondaryRegions = setOf(MuscleRegion.DELTOIDS),
                    displayMode = MuscleMapDisplayMode.MODE_2D,
                    isStretchExercise = true,
                    muscleMapConfidence = SubmuscleConfidence.MEDIUM
                )
            }
        }

        composeRule.onNodeWithTag("exercise_muscles_legend_primary", useUnmergedTree = true)
            .assertIsDisplayed()
            .assert(hasAnyDescendant(hasText(stretchedLabel)))
        composeRule.onNodeWithTag("exercise_muscles_legend_secondary", useUnmergedTree = true)
            .assertIsDisplayed()
            .assert(hasAnyDescendant(hasText(secondaryLabel)))
        composeRule.onNodeWithTag("exercise_muscles_estimate_note", useUnmergedTree = true)
            .assertIsDisplayed()

        val palette2d = computeBodyMapPalette(
            com.example.ui.theme.LightColorScheme,
            confidence = SubmuscleConfidence.MEDIUM
        )
        val palette3d = computeMuscle3dStylePalette(
            com.example.ui.theme.LightColorScheme,
            confidence = SubmuscleConfidence.MEDIUM
        )
        assertNotEquals(
            resolveExerciseSecondaryLegendColor(
                palette2d = palette2d,
                secondary3dArgb = palette3d.secondaryArgb,
                show2dFigures = true,
                isStretchExercise = true
            ),
            resolveExerciseSecondaryLegendColor(
                palette2d = palette2d,
                secondary3dArgb = palette3d.secondaryArgb,
                show2dFigures = false,
                isStretchExercise = true
            )
        )
    }
}
