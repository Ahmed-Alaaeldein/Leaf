package com.example.bodymeasurements.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.bodymeasurements.domain.BodyMeasurementFormatting
import com.example.ui.theme.CardBorderWidth
import com.example.ui.theme.CardElevation
import com.example.ui.theme.CardShape
import com.example.ui.theme.LocalLeafTokens
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.Spacing12
import com.example.ui.theme.Spacing16
import com.example.ui.theme.Spacing4
import com.example.ui.theme.Spacing8
import com.example.ui.theme.leafButtonShape
import com.example.ui.theme.leafCardBorder
import com.example.ui.theme.leafCardColors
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
internal fun BodyMeasurementsSyncCard(
    hcEnabled: Boolean,
    bannerState: BodyMeasurementsHcBannerState,
    isSyncing: Boolean,
    lastSyncMs: Long?,
    zoneId: ZoneId,
    onToggleHcEnabled: (Boolean) -> Unit,
    onGrantPermissionsClick: () -> Unit,
    onInstallOrUpdateClick: () -> Unit,
    onOpenHcSettingsClick: () -> Unit,
    onSyncNowClick: () -> Unit
) {
    val dateTimeFormatter = remember {
        PinnedLocaleFormatters.localizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    }
    val lastSyncedText = if (lastSyncMs != null) {
        val formatted = Instant.ofEpochMilli(lastSyncMs).atZone(zoneId).format(dateTimeFormatter)
        stringResource(R.string.body_meas_last_synced_format, formatted)
    } else {
        stringResource(R.string.body_meas_never_synced)
    }

    Card(
        shape = leafPick(CardShape) { leafCardShape() },
        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
        border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outlineVariant)) { leafCardBorder() },
        elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) {
            CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation)
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("body_meas_sync_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing12),
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing16)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val useStacked = LocalDensity.current.fontScale >= 1.4f || maxWidth < 260.dp
                if (useStacked) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(Spacing8),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing4)) {
                            Text(
                                text = stringResource(R.string.body_meas_hc_toggle_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.body_meas_hc_toggle_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = hcEnabled,
                            onCheckedChange = onToggleHcEnabled,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("body_meas_hc_switch")
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(Spacing4),
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = Spacing8)
                        ) {
                            Text(
                                text = stringResource(R.string.body_meas_hc_toggle_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.body_meas_hc_toggle_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = hcEnabled,
                            onCheckedChange = onToggleHcEnabled,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("body_meas_hc_switch")
                        )
                    }
                }
            }

            HcPermissionBannerContent(
                bannerState = bannerState,
                onGrantPermissionsClick = onGrantPermissionsClick,
                onInstallOrUpdateClick = onInstallOrUpdateClick,
                onOpenHcSettingsClick = onOpenHcSettingsClick
            )

            val canSync = hcEnabled && !isSyncing &&
                (bannerState == BodyMeasurementsHcBannerState.AllGranted ||
                    bannerState is BodyMeasurementsHcBannerState.PartialGrant)

            Button(
                onClick = onSyncNowClick,
                enabled = canSync,
                shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget)
                    .testTag("body_meas_sync_now_button")
            ) {
                Text(
                    text = stringResource(
                        if (isSyncing) R.string.body_meas_syncing else R.string.body_meas_sync_action
                    )
                )
            }

            Text(
                text = lastSyncedText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("body_meas_last_synced_text")
            )

            Text(
                text = stringResource(R.string.body_meas_import_window_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("body_meas_import_window_note")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HcPermissionBannerContent(
    bannerState: BodyMeasurementsHcBannerState,
    onGrantPermissionsClick: () -> Unit,
    onInstallOrUpdateClick: () -> Unit,
    onOpenHcSettingsClick: () -> Unit
) {
    when (bannerState) {
        BodyMeasurementsHcBannerState.Disabled -> {
            Text(
                text = stringResource(R.string.body_meas_hc_disabled_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("body_meas_hc_banner_disabled")
            )
        }

        BodyMeasurementsHcBannerState.Unavailable -> {
            Text(
                text = stringResource(R.string.body_meas_hc_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("body_meas_hc_banner_unavailable")
            )
        }

        BodyMeasurementsHcBannerState.UpdateRequired -> {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing8),
                modifier = Modifier.testTag("body_meas_hc_banner_update_required")
            ) {
                Text(
                    text = stringResource(R.string.body_meas_hc_update_required),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onInstallOrUpdateClick,
                    shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                    colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                    border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MinTouchTarget)
                        .testTag("body_meas_hc_update_button")
                ) {
                    Text(text = stringResource(R.string.health_connect_action_install_or_update))
                }
            }
        }

        BodyMeasurementsHcBannerState.NeedsGrant -> {
            OutlinedButton(
                onClick = onGrantPermissionsClick,
                shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget)
                    .testTag("body_meas_hc_grant_button")
            ) {
                Text(text = stringResource(R.string.body_meas_hc_grant_permissions))
            }
        }

        is BodyMeasurementsHcBannerState.PartialGrant -> {
            val missingNames = bannerState.missingMetrics
                .map { stringResource(BodyMeasurementFormatting.metricNameResId(it)) }
                .joinToString(", ")
            Surface(
                shape = leafPick(CardShape) { leafCardShape() },
                color = leafPick(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) { leafSurfaceChipColor() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outlineVariant)) { leafCardBorder() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("body_meas_hc_banner_partial")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing8),
                    modifier = Modifier.padding(Spacing12)
                ) {
                    Text(
                        text = stringResource(R.string.body_meas_hc_partial_permissions),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.body_meas_hc_missing_types_format, missingNames),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("body_meas_hc_missing_types_text")
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing8),
                        verticalArrangement = Arrangement.spacedBy(Spacing8),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onGrantPermissionsClick,
                            shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                            colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                            border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("body_meas_hc_grant_button")
                        ) {
                            Text(text = stringResource(R.string.body_meas_hc_grant_permissions))
                        }
                        TextButton(
                            onClick = onOpenHcSettingsClick,
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("body_meas_hc_settings_button")
                        ) {
                            Text(text = stringResource(R.string.body_meas_hc_manage_permissions))
                        }
                    }
                }
            }
        }

        is BodyMeasurementsHcBannerState.DeniedOpenSettings -> {
            val missingNames = bannerState.missingMetrics
                .map { stringResource(BodyMeasurementFormatting.metricNameResId(it)) }
                .joinToString(", ")
            Surface(
                shape = leafPick(CardShape) { leafCardShape() },
                color = leafPick(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)) { leafSurfaceChipColor() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("body_meas_hc_banner_denied")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing8),
                    modifier = Modifier.padding(Spacing12)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing8)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = stringResource(R.string.body_meas_hc_denied_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (missingNames.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.body_meas_hc_missing_types_format, missingNames),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("body_meas_hc_missing_types_text")
                        )
                    }
                    Text(
                        text = stringResource(R.string.body_meas_hc_denied_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing8),
                        verticalArrangement = Arrangement.spacedBy(Spacing8),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onGrantPermissionsClick,
                            shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                            colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                            border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("body_meas_hc_grant_button")
                        ) {
                            Text(text = stringResource(R.string.health_connect_action_connect_again))
                        }
                        OutlinedButton(
                            onClick = onOpenHcSettingsClick,
                            shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                            colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                            border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("body_meas_hc_settings_button")
                        ) {
                            Text(text = stringResource(R.string.body_meas_hc_manage_permissions))
                        }
                    }
                }
            }
        }

        BodyMeasurementsHcBannerState.AllGranted -> {
            Text(
                text = stringResource(R.string.body_meas_hc_all_granted),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("body_meas_hc_banner_all_granted")
            )
        }
    }
}
