package com.example.settings.ui

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.healthconnect.hydration.domain.HydrationSyncStateStatus
import com.example.healthconnect.hydration.domain.HydrationSyncStatus
import com.example.settings.data.ThemeMode
import com.example.ui.theme.Spacing16
import com.example.ui.theme.WorkoutFitnessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HydrationHealthConnectSectionLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun mountSectionInCard(
        uiState: HydrationExportUiState,
        widthDp: Dp = 412.dp,
        heightDp: Dp = 800.dp,
        fontScale: Float = 1.3f,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        onConfirmRemoveExported: () -> Unit = {}
    ) {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale),
                LocalLayoutDirection provides layoutDirection
            ) {
                WorkoutFitnessTheme(themeMode = ThemeMode.LIGHT) {
                    Box(
                        modifier = Modifier
                            .width(widthDp)
                            .height(heightDp)
                            .padding(Spacing16)
                    ) {
                        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("test_hc_hydration_card")
                            ) {
                                Column(modifier = Modifier.padding(Spacing16)) {
                                    HydrationHealthConnectSection(
                                        uiState = uiState,
                                        onToggleWrite = {},
                                        onReRequestPermission = {},
                                        onSyncNow = {},
                                        onConfirmRemoveExported = onConfirmRemoveExported,
                                        zoneId = ZoneOffset.UTC
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    @Config(qualifiers = "w412dp-h800dp")
    fun `renders cleanly at 412dp fontScale 1_3 in English LTR with controls inside card`() {
        mountSectionInCard(
            uiState = HydrationExportUiState(
                writeEnabled = true,
                lastWriteTimeMs = 1_765_000_000_000L,
                syncStatus = HydrationSyncStatus(state = HydrationSyncStateStatus.NO_PERMISSION),
                exportedCount = 12,
                pendingCount = 3
            ),
            widthDp = 412.dp,
            fontScale = 1.3f,
            layoutDirection = LayoutDirection.Ltr
        )

        val cardBounds = composeRule.onNodeWithTag("test_hc_hydration_card")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()

        val tags = listOf(
            "settings_hc_hydration_section",
            "settings_hc_hydration_row",
            "settings_hc_hydration_switch",
            "settings_hc_hydration_help",
            "settings_hc_hydration_permission_removed_banner",
            "settings_hc_hydration_rerequest_button",
            "settings_hc_hydration_status_summary",
            "settings_hc_hydration_sync_now_button",
            "settings_hc_hydration_remove_button"
        )
        for (tag in tags) {
            val node = composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
            val bounds = node.getUnclippedBoundsInRoot()
            assertTrue(
                "$tag left (${bounds.left}) outside card (${cardBounds.left})",
                bounds.left >= cardBounds.left - 1.dp
            )
            assertTrue(
                "$tag right (${bounds.right}) outside card (${cardBounds.right})",
                bounds.right <= cardBounds.right + 1.dp
            )
        }

        for (buttonTag in listOf(
            "settings_hc_hydration_row",
            "settings_hc_hydration_rerequest_button",
            "settings_hc_hydration_sync_now_button",
            "settings_hc_hydration_remove_button"
        )) {
            val bounds = composeRule.onNodeWithTag(buttonTag).getUnclippedBoundsInRoot()
            assertTrue(
                "$buttonTag touch height < 48dp: $bounds",
                (bounds.bottom - bounds.top) >= 47.dp
            )
        }
    }

    @Test
    @Config(qualifiers = "ar-rEG-w412dp-h800dp")
    fun `renders cleanly at 412dp fontScale 1_3 in Arabic RTL with controls inside card and mirrored`() {
        mountSectionInCard(
            uiState = HydrationExportUiState(
                writeEnabled = true,
                lastWriteTimeMs = 1_765_000_000_000L,
                syncStatus = HydrationSyncStatus(state = HydrationSyncStateStatus.IDLE),
                exportedCount = 7,
                pendingCount = 0
            ),
            widthDp = 412.dp,
            fontScale = 1.3f,
            layoutDirection = LayoutDirection.Rtl
        )

        val cardBounds = composeRule.onNodeWithTag("test_hc_hydration_card")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()

        for (tag in listOf(
            "settings_hc_hydration_row",
            "settings_hc_hydration_switch",
            "settings_hc_hydration_status_summary",
            "settings_hc_hydration_sync_now_button",
            "settings_hc_hydration_remove_button"
        )) {
            val bounds = composeRule.onNodeWithTag(tag)
                .performScrollTo()
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            assertTrue("$tag left outside card in RTL: $bounds vs $cardBounds", bounds.left >= cardBounds.left - 1.dp)
            assertTrue("$tag right outside card in RTL: $bounds vs $cardBounds", bounds.right <= cardBounds.right + 1.dp)
        }

        val summaryBounds = composeRule.onNodeWithTag("settings_hc_hydration_status_summary").getUnclippedBoundsInRoot()
        val syncBounds = composeRule.onNodeWithTag("settings_hc_hydration_sync_now_button").getUnclippedBoundsInRoot()
        assertTrue(
            "In RTL at 412dp, summary ($summaryBounds) should sit to the right of Sync now button ($syncBounds)",
            summaryBounds.left >= syncBounds.right - 1.dp
        )
    }

    @Test
    @Config(qualifiers = "w280dp-h800dp")
    fun `stacks Sync now below status summary on narrow width`() {
        mountSectionInCard(
            uiState = HydrationExportUiState(
                writeEnabled = true,
                syncStatus = HydrationSyncStatus(state = HydrationSyncStateStatus.IDLE)
            ),
            widthDp = 280.dp,
            fontScale = 1.0f,
            layoutDirection = LayoutDirection.Ltr
        )

        val summaryBounds = composeRule.onNodeWithTag("settings_hc_hydration_status_summary")
            .performScrollTo()
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val syncBounds = composeRule.onNodeWithTag("settings_hc_hydration_sync_now_button")
            .performScrollTo()
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()

        assertTrue(
            "Expected Sync now ($syncBounds) to stack below summary ($summaryBounds) when narrow",
            syncBounds.top >= summaryBounds.bottom - 1.dp
        )
    }

    @Test
    fun `remove confirm dialog shows also-off note when writeEnabled is true`() {
        var confirmedWhenOn = false
        mountSectionInCard(
            uiState = HydrationExportUiState(
                writeEnabled = true,
                syncStatus = HydrationSyncStatus(state = HydrationSyncStateStatus.IDLE)
            ),
            onConfirmRemoveExported = { confirmedWhenOn = true }
        )

        composeRule.onNodeWithTag("settings_hc_hydration_remove_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_hc_hydration_remove_confirm_body").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_hc_hydration_remove_also_off_note").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_hc_hydration_remove_confirm_action").performClick()
        composeRule.waitForIdle()
        assertTrue(confirmedWhenOn)
    }

    @Test
    fun `remove confirm dialog hides also-off note when writeEnabled is false`() {
        mountSectionInCard(
            uiState = HydrationExportUiState(
                writeEnabled = false,
                syncStatus = HydrationSyncStatus(state = HydrationSyncStateStatus.DISABLED)
            )
        )

        composeRule.onNodeWithTag("settings_hc_hydration_remove_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_hc_hydration_remove_confirm_body").assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("settings_hc_hydration_remove_also_off_note")
                .fetchSemanticsNodes()
                .size
        )
    }
}
