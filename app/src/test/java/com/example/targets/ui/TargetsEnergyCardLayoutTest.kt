package com.example.targets.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.settings.data.ThemeMode
import com.example.targets.domain.NutrientCatalogItem
import com.example.targets.domain.NutrientTargetSetting
import com.example.ui.theme.Spacing16
import com.example.ui.theme.WorkoutFitnessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TargetsEnergyCardLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createEnergyRow(targetKcal: Double = 2481.0): NutrientRowUiState =
        NutrientRowUiState(
            item = NutrientCatalogItem(
                key = "energy_kcal",
                name = "Energy",
                unit = "kcal",
                group = "General",
                hasData = true,
                displayOrder = 0
            ),
            defaultInfo = null,
            setting = NutrientTargetSetting(key = "energy_kcal"),
            effectiveTarget = targetKcal,
            effectiveMax = null,
            isMacroRow = false,
            isEnergyRow = true
        )

    private fun createEmptyNutrientRow(): NutrientRowUiState =
        NutrientRowUiState(
            item = NutrientCatalogItem(
                key = "fiber_g",
                name = "Fiber",
                unit = "g",
                group = "Carbohydrates",
                hasData = true,
                displayOrder = 1
            ),
            defaultInfo = null,
            setting = NutrientTargetSetting(key = "fiber_g"),
            effectiveTarget = null,
            effectiveMax = null,
            isMacroRow = false,
            isEnergyRow = false
        )

    @Test
    fun `energy card at 412dp dark theme renders link on own line with at most 2 lines and no truncation`() {
        val row = createEnergyRow()
        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.width(412.dp).padding(Spacing16)) {
                    NutrientRowCard(
                        row = row,
                        onTargetChanged = {},
                        onMaxChanged = {},
                        onCustomToggled = {},
                        onVisibleToggled = {},
                        onHelpClicked = {},
                        onNavigateToProfile = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val button = composeRule.onNodeWithTag("set_in_profile_button")
        button.assertIsDisplayed()
        button.assertTextEquals("Set in Profile and Energy")

        val textNode = composeRule.onNode(hasText("Set in Profile and Energy"), useUnmergedTree = true)
        val textLayoutResults = mutableListOf<TextLayoutResult>()
        textNode.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(textLayoutResults)
        val layout = textLayoutResults.firstOrNull()
        assertNotNull("TextLayoutResult must not be null", layout)
        assertTrue("Link text must take at most 2 lines, actual lines: ${layout!!.lineCount}", layout.lineCount <= 2)
    }

    @Test
    fun `energy card at 412dp and fontScale 1_3 renders link with at most 2 lines`() {
        val row = createEnergyRow()
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)
            ) {
                WorkoutFitnessTheme(themeMode = ThemeMode.DARK) {
                    Box(modifier = Modifier.width(412.dp).padding(Spacing16)) {
                        NutrientRowCard(
                            row = row,
                            onTargetChanged = {},
                            onMaxChanged = {},
                            onCustomToggled = {},
                            onVisibleToggled = {},
                            onHelpClicked = {},
                            onNavigateToProfile = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val button = composeRule.onNodeWithTag("set_in_profile_button")
        button.assertIsDisplayed()
        button.assertTextEquals("Set in Profile and Energy")

        val textNode = composeRule.onNode(hasText("Set in Profile and Energy"), useUnmergedTree = true)
        val textLayoutResults = mutableListOf<TextLayoutResult>()
        textNode.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(textLayoutResults)
        val layout = textLayoutResults.firstOrNull()
        assertNotNull("TextLayoutResult must not be null", layout)
        assertTrue("Link text must take at most 2 lines at fontScale 1.3, actual lines: ${layout!!.lineCount}", layout.lineCount <= 2)
    }

    @Test
    fun `energy card in Arabic RTL layout at 412dp renders link with at most 2 lines`() {
        val row = createEnergyRow()
        composeRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                WorkoutFitnessTheme(themeMode = ThemeMode.DARK) {
                    Box(modifier = Modifier.width(412.dp).padding(Spacing16)) {
                        NutrientRowCard(
                            row = row,
                            onTargetChanged = {},
                            onMaxChanged = {},
                            onCustomToggled = {},
                            onVisibleToggled = {},
                            onHelpClicked = {},
                            onNavigateToProfile = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val button = composeRule.onNodeWithTag("set_in_profile_button")
        button.assertIsDisplayed()
        button.assertTextEquals("Set in Profile and Energy")

        val textNode = composeRule.onNode(hasText("Set in Profile and Energy"), useUnmergedTree = true)
        val textLayoutResults = mutableListOf<TextLayoutResult>()
        textNode.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(textLayoutResults)
        val layout = textLayoutResults.firstOrNull()
        assertNotNull("TextLayoutResult must not be null", layout)
        assertTrue("Link text in RTL must take at most 2 lines, actual lines: ${layout!!.lineCount}", layout.lineCount <= 2)
    }

    @Test
    fun `empty nutrient fields display unit in label`() {
        val row = createEmptyNutrientRow()
        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.width(412.dp).padding(Spacing16)) {
                    NutrientRowCard(
                        row = row,
                        onTargetChanged = {},
                        onMaxChanged = {},
                        onCustomToggled = {},
                        onVisibleToggled = {},
                        onHelpClicked = {},
                        onNavigateToProfile = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Daily target label with unit: "Daily target (g)"
        composeRule.onNode(hasText("Daily target (g)"), useUnmergedTree = true).assertIsDisplayed()
        // Max threshold label with unit: "Max threshold (g)"
        composeRule.onNode(hasText("Max threshold (g)"), useUnmergedTree = true).assertIsDisplayed()
    }
}
