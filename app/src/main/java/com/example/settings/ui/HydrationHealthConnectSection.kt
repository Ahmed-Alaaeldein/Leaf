package com.example.settings.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.healthconnect.hydration.domain.HydrationSyncStateStatus
import com.example.ui.components.appSwitchColors
import com.example.ui.components.appSwitchThumbContent
import com.example.ui.theme.CardBorderWidth
import com.example.ui.theme.CardShape
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.Spacing12
import com.example.ui.theme.Spacing4
import com.example.ui.theme.Spacing8
import com.example.ui.theme.leafButtonShape
import com.example.ui.theme.leafCardBorder
import com.example.ui.theme.leafCardShape
import com.example.ui.theme.leafOutlinedButtonBorder
import com.example.ui.theme.leafOutlinedButtonColors
import com.example.ui.theme.leafPick
import com.example.ui.theme.leafPrimaryButtonColors
import com.example.ui.theme.leafSurfaceChipColor
import com.example.util.PinnedLocaleFormatters
import java.time.Instant
import java.time.ZoneId
import java.time.format.FormatStyle

@Composable
internal fun HydrationHealthConnectSection(
    uiState: HydrationExportUiState,
    onToggleWrite: (Boolean) -> Unit,
    onReRequestPermission: () -> Unit,
    onSyncNow: () -> Unit,
    onConfirmRemoveExported: () -> Unit,
    modifier: Modifier = Modifier,
    zoneId: ZoneId = ZoneId.systemDefault()
) {
    var showRemoveConfirmDialog by remember { mutableStateOf(false) }

    val statusTextRes = when (uiState.syncStatus.state) {
        HydrationSyncStateStatus.DISABLED -> R.string.hc_hydration_status_disabled
        HydrationSyncStateStatus.NO_PERMISSION -> R.string.hc_hydration_status_no_permission
        HydrationSyncStateStatus.UNAVAILABLE -> R.string.hc_hydration_status_unavailable
        HydrationSyncStateStatus.IDLE -> R.string.hc_hydration_status_idle
        HydrationSyncStateStatus.SYNCING -> R.string.hc_hydration_status_syncing
        HydrationSyncStateStatus.ERROR -> R.string.hc_hydration_status_error
    }

    val lastExportFormatter = remember {
        PinnedLocaleFormatters.localizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    }
    val lastExportText = uiState.lastWriteTimeMs?.let { epochMs ->
        val formatted = Instant.ofEpochMilli(epochMs).atZone(zoneId).format(lastExportFormatter)
        stringResource(R.string.hc_hydration_last_export_format, formatted)
    } ?: stringResource(R.string.hc_hydration_last_export_never)

    val countsText = stringResource(
        R.string.hc_hydration_counts_format,
        PinnedLocaleFormatters.formatInteger(uiState.exportedCount),
        PinnedLocaleFormatters.formatInteger(uiState.pendingCount)
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = Spacing8)
            .testTag("settings_hc_hydration_section")
    ) {
        Text(
            text = stringResource(R.string.hc_hydration_section_subtitle),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(Spacing4))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing12),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget)
                .clickable { onToggleWrite(!uiState.writeEnabled) }
                .padding(vertical = Spacing4)
                .testTag("settings_hc_hydration_row")
        ) {
            Text(
                text = stringResource(R.string.hc_hydration_switch_title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = uiState.writeEnabled,
                onCheckedChange = onToggleWrite,
                colors = appSwitchColors(),
                thumbContent = appSwitchThumbContent(uiState.writeEnabled),
                modifier = Modifier.testTag("settings_hc_hydration_switch")
            )
        }

        Spacer(modifier = Modifier.height(Spacing4))

        Text(
            text = stringResource(R.string.hc_hydration_switch_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("settings_hc_hydration_help")
        )

        if (uiState.showDeniedMessage) {
            Spacer(modifier = Modifier.height(Spacing8))
            Text(
                text = stringResource(R.string.hc_hydration_permission_denied_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("settings_hc_hydration_denied_note")
            )
        }

        if (uiState.showPermissionRemovedBanner) {
            Spacer(modifier = Modifier.height(Spacing8))
            Surface(
                shape = leafPick(CardShape) { leafCardShape() },
                color = leafPick(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                    leafSurfaceChipColor()
                },
                border = leafPick(
                    BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outlineVariant)
                ) { leafCardBorder() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_hc_hydration_permission_removed_banner")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing8),
                    modifier = Modifier.padding(Spacing12)
                ) {
                    Text(
                        text = stringResource(R.string.hc_hydration_banner_permission_removed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("settings_hc_hydration_permission_removed_text")
                    )
                    OutlinedButton(
                        onClick = onReRequestPermission,
                        shape = leafPick(ButtonDefaults.outlinedShape) { leafButtonShape() },
                        colors = leafPick(ButtonDefaults.outlinedButtonColors()) {
                            leafOutlinedButtonColors()
                        },
                        border = leafPick(ButtonDefaults.outlinedButtonBorder(enabled = true)) {
                            leafOutlinedButtonBorder()
                        },
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .testTag("settings_hc_hydration_rerequest_button")
                    ) {
                        Text(text = stringResource(R.string.hc_hydration_action_rerequest_permission))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(Spacing12))

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackControls = LocalDensity.current.fontScale >= 1.4f || maxWidth < 260.dp
            if (stackControls) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing8),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HydrationSyncStatusSummary(
                        statusText = stringResource(
                            R.string.hc_hydration_status_label,
                            stringResource(statusTextRes)
                        ),
                        lastExportText = lastExportText,
                        countsText = countsText
                    )
                    Button(
                        onClick = onSyncNow,
                        enabled = uiState.canSyncNow,
                        shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                        colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MinTouchTarget)
                            .testTag("settings_hc_hydration_sync_now_button")
                    ) {
                        Text(text = stringResource(R.string.hc_hydration_action_sync_now))
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing12),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HydrationSyncStatusSummary(
                        statusText = stringResource(
                            R.string.hc_hydration_status_label,
                            stringResource(statusTextRes)
                        ),
                        lastExportText = lastExportText,
                        countsText = countsText,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onSyncNow,
                        enabled = uiState.canSyncNow,
                        shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                        colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                        contentPadding = PaddingValues(horizontal = Spacing12, vertical = Spacing8),
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .testTag("settings_hc_hydration_sync_now_button")
                    ) {
                        Text(text = stringResource(R.string.hc_hydration_action_sync_now))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(Spacing4))

        TextButton(
            onClick = { showRemoveConfirmDialog = true },
            enabled = uiState.canRemoveExported,
            contentPadding = PaddingValues(horizontal = Spacing8, vertical = Spacing4),
            modifier = Modifier
                .heightIn(min = MinTouchTarget)
                .testTag("settings_hc_hydration_remove_button")
        ) {
            Text(
                text = stringResource(R.string.hc_hydration_action_remove_exported),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }

    if (showRemoveConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirmDialog = false },
            title = {
                Text(text = stringResource(R.string.hc_hydration_remove_confirm_title))
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing12)) {
                    Text(
                        text = stringResource(R.string.hc_hydration_remove_confirm_body),
                        modifier = Modifier.testTag("settings_hc_hydration_remove_confirm_body")
                    )
                    if (uiState.writeEnabled) {
                        Text(
                            text = stringResource(R.string.hc_hydration_remove_also_off_note),
                            modifier = Modifier.testTag("settings_hc_hydration_remove_also_off_note")
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveConfirmDialog = false
                        onConfirmRemoveExported()
                    },
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .testTag("settings_hc_hydration_remove_confirm_action")
                ) {
                    Text(text = stringResource(R.string.hc_hydration_remove_confirm_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRemoveConfirmDialog = false },
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .testTag("settings_hc_hydration_remove_cancel_action")
                ) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun HydrationSyncStatusSummary(
    statusText: String,
    lastExportText: String,
    countsText: String,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing4),
        modifier = modifier.testTag("settings_hc_hydration_status_summary")
    ) {
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("settings_hc_hydration_status_text")
        )
        Text(
            text = lastExportText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("settings_hc_hydration_last_export_text")
        )
        Text(
            text = countsText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("settings_hc_hydration_counts_text")
        )
    }
}
