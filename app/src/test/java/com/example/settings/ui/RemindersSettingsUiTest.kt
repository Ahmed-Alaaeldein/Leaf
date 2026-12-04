package com.example.settings.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.reminders.domain.ReminderId
import com.example.reminders.domain.RemindersConfig
import com.example.reminders.domain.SingleReminderConfig
import com.example.ui.theme.WorkoutFitnessTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w320dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RemindersSettingsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun allOffState320dpScale2FitsNoClip() {
        val density = Density(density = 2.0f, fontScale = 2.0f)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides density) {
                WorkoutFitnessTheme {
                    Box(
                        modifier = Modifier
                            .width(320.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        RemindersSettingsCard(
                            config = RemindersConfig(masterEnabled = false),
                            permissionBannerState = ReminderPermissionBannerState.NONE,
                            onToggleMaster = {},
                            onToggleReminder = { _, _ -> },
                            onUpdateTime = { _, _ -> },
                            onUpdateDays = { _, _ -> },
                            onGrantPermission = {},
                            onOpenNotificationSettings = {}
                        )
                    }
                }
            }
        }

        val cardNode = composeRule.onNodeWithTag("settings_reminders_card")
        cardNode.assertIsDisplayed()
        val bounds = cardNode.getUnclippedBoundsInRoot()
        assertTrue("Card width must not exceed 320dp on narrow screen", (bounds.right - bounds.left) <= 321.dp)
    }

    @Test
    fun permissionMissingShowsNeutralCta() {
        composeRule.setContent {
            WorkoutFitnessTheme {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    RemindersSettingsCard(
                        config = RemindersConfig(masterEnabled = true),
                        permissionBannerState = ReminderPermissionBannerState.NEEDS_GRANT,
                        onToggleMaster = {},
                        onToggleReminder = { _, _ -> },
                        onUpdateTime = { _, _ -> },
                        onUpdateDays = { _, _ -> },
                        onGrantPermission = {},
                        onOpenNotificationSettings = {}
                    )
                }
            }
        }

        val grantButton = composeRule.onNodeWithTag("settings_reminders_perm_grant_button")
        grantButton.performScrollTo()
        grantButton.assertIsDisplayed()
        grantButton.assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun oneEnabledShowsTimeAndChips48dp() {
        val config = RemindersConfig(
            masterEnabled = true,
            workout = SingleReminderConfig(
                id = ReminderId.WORKOUT,
                enabled = true,
                time = LocalTime.of(18, 0),
                days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
            )
        )

        composeRule.setContent {
            WorkoutFitnessTheme {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    RemindersSettingsCard(
                        config = config,
                        permissionBannerState = ReminderPermissionBannerState.NONE,
                        onToggleMaster = {},
                        onToggleReminder = { _, _ -> },
                        onUpdateTime = { _, _ -> },
                        onUpdateDays = { _, _ -> },
                        onGrantPermission = {},
                        onOpenNotificationSettings = {}
                    )
                }
            }
        }

        val timeButton = composeRule.onNodeWithTag("settings_reminders_time_workout", useUnmergedTree = true)
        timeButton.performScrollTo()
        timeButton.assertIsDisplayed()
        timeButton.assertHeightIsAtLeast(48.dp)

        val mondayChip = composeRule.onNodeWithTag("settings_reminders_chip_workout_1", useUnmergedTree = true)
        mondayChip.performScrollTo()
        mondayChip.assertIsDisplayed()
        mondayChip.assertHeightIsAtLeast(48.dp)
    }
}
