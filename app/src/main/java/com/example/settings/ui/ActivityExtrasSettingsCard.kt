package com.example.settings.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.example.R
import com.example.settings.data.DistanceUnit
import com.example.ui.components.appSwitchColors
import com.example.ui.components.appSwitchThumbContent
import com.example.ui.theme.CardBorderWidth
import com.example.ui.theme.CardElevation
import com.example.ui.theme.CardShape
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.Spacing12
import com.example.ui.theme.Spacing16
import com.example.ui.theme.Spacing4
import com.example.ui.theme.Spacing8

@Composable
internal fun ActivityExtrasSettingsCard(
    distanceEnabled: Boolean,
    exerciseEnabled: Boolean,
    totalCaloriesEnabled: Boolean,
    distanceUnit: DistanceUnit,
    bannerState: VitalsPermissionBannerState,
    onToggleDistance: (Boolean) -> Unit,
    onToggleExercise: (Boolean) -> Unit,
    onToggleTotalCalories: (Boolean) -> Unit,
    onDistanceUnitSelected: (DistanceUnit) -> Unit,
    onGrantPermissions: () -> Unit,
    onOpenHealthConnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val anyEnabled = distanceEnabled || exerciseEnabled || totalCaloriesEnabled

    Card(
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = CardElevation),
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_activity_extras_card")
    ) {
        Column(modifier = Modifier.padding(Spacing16)) {
            Text(
                text = stringResource(R.string.activity_extras_section_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(Spacing4))

            Text(
                text = stringResource(R.string.activity_extras_setting_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("settings_activity_extras_desc")
            )

            Spacer(modifier = Modifier.height(Spacing8))

            ActivityExtraSwitchRow(
                label = stringResource(R.string.activity_extras_switch_distance),
                checked = distanceEnabled,
                onCheckedChange = onToggleDistance,
                rowTag = "settings_activity_distance_row",
                switchTag = "settings_activity_distance_switch"
            )

            ActivityExtraSwitchRow(
                label = stringResource(R.string.activity_extras_switch_exercise),
                checked = exerciseEnabled,
                onCheckedChange = onToggleExercise,
                rowTag = "settings_activity_exercise_row",
                switchTag = "settings_activity_exercise_switch"
            )

            ActivityExtraSwitchRow(
                label = stringResource(R.string.activity_extras_switch_total_calories),
                checked = totalCaloriesEnabled,
                onCheckedChange = onToggleTotalCalories,
                rowTag = "settings_activity_total_cal_row",
                switchTag = "settings_activity_total_cal_switch"
            )

            if (anyEnabled) {
                when (bannerState) {
                    VitalsPermissionBannerState.DENIED_OPEN_SETTINGS -> {
                        Spacer(modifier = Modifier.height(Spacing12))
                        Text(
                            text = stringResource(R.string.activity_extras_perm_denied_instruction),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("settings_activity_denied_instruction")
                        )
                        Spacer(modifier = Modifier.height(Spacing8))
                        OutlinedButton(
                            onClick = onOpenHealthConnect,
                            shape = CardShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MinTouchTarget)
                                .testTag("settings_activity_open_hc_button")
                        ) {
                            Text(text = stringResource(R.string.vitals_action_open_health_connect))
                        }
                    }

                    VitalsPermissionBannerState.NEEDS_GRANT -> {
                        Spacer(modifier = Modifier.height(Spacing12))
                        Button(
                            onClick = onGrantPermissions,
                            shape = CardShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MinTouchTarget)
                                .testTag("settings_activity_grant_button")
                        ) {
                            Text(text = stringResource(R.string.vitals_action_grant_permissions))
                        }
                        Spacer(modifier = Modifier.height(Spacing4))
                        TextButton(
                            onClick = onOpenHealthConnect,
                            contentPadding = PaddingValues(horizontal = Spacing8, vertical = Spacing4),
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("settings_activity_open_hc_button")
                        ) {
                            Text(
                                text = stringResource(R.string.vitals_action_open_health_connect),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    VitalsPermissionBannerState.UNAVAILABLE -> {
                        Spacer(modifier = Modifier.height(Spacing8))
                        Text(
                            text = stringResource(R.string.vitals_status_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("settings_activity_status_text")
                        )
                    }

                    VitalsPermissionBannerState.UPDATE_REQUIRED -> {
                        Spacer(modifier = Modifier.height(Spacing8))
                        Text(
                            text = stringResource(R.string.vitals_status_update_required),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("settings_activity_status_text")
                        )
                        Spacer(modifier = Modifier.height(Spacing4))
                        TextButton(
                            onClick = onOpenHealthConnect,
                            contentPadding = PaddingValues(horizontal = Spacing8, vertical = Spacing4),
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("settings_activity_open_hc_button")
                        ) {
                            Text(
                                text = stringResource(R.string.vitals_action_open_health_connect),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    VitalsPermissionBannerState.NONE -> {
                        Spacer(modifier = Modifier.height(Spacing4))
                        TextButton(
                            onClick = onOpenHealthConnect,
                            contentPadding = PaddingValues(horizontal = Spacing8, vertical = Spacing4),
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("settings_activity_open_hc_button")
                        ) {
                            Text(
                                text = stringResource(R.string.vitals_action_open_health_connect),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = Spacing8)
            )

            Text(
                text = stringResource(R.string.activity_extras_distance_unit_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(Spacing4))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .testTag("settings_activity_distance_unit_group")
            ) {
                ActivityUnitRadioRow(
                    label = stringResource(R.string.activity_extras_unit_km),
                    selected = distanceUnit == DistanceUnit.KILOMETERS,
                    onClick = { onDistanceUnitSelected(DistanceUnit.KILOMETERS) },
                    testTag = "settings_activity_unit_km"
                )
                ActivityUnitRadioRow(
                    label = stringResource(R.string.activity_extras_unit_mi),
                    selected = distanceUnit == DistanceUnit.MILES,
                    onClick = { onDistanceUnitSelected(DistanceUnit.MILES) },
                    testTag = "settings_activity_unit_mi"
                )
            }
        }
    }
}

@Composable
private fun ActivityExtraSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    rowTag: String,
    switchTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing12),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = Spacing4)
            .testTag(rowTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = appSwitchColors(),
            thumbContent = appSwitchThumbContent(checked),
            modifier = Modifier.testTag(switchTag)
        )
    }
}

@Composable
private fun ActivityUnitRadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(vertical = Spacing4)
            .testTag(testTag)
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
                unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
        Spacer(modifier = Modifier.width(Spacing8))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
