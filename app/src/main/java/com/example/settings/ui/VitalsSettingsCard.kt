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
import com.example.settings.data.VitalsGlucoseUnit
import com.example.settings.data.VitalsTempUnit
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
internal fun VitalsSettingsCard(
    enabled: Boolean,
    bannerState: VitalsPermissionBannerState,
    onToggle: (Boolean) -> Unit,
    onGrantPermissions: () -> Unit,
    onOpenHealthConnect: () -> Unit,
    temperatureUnit: VitalsTempUnit = VitalsTempUnit.CELSIUS,
    bloodGlucoseUnit: VitalsGlucoseUnit = VitalsGlucoseUnit.MG_DL,
    onTemperatureUnitSelected: (VitalsTempUnit) -> Unit = {},
    onBloodGlucoseUnitSelected: (VitalsGlucoseUnit) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Card(
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = CardElevation),
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_vitals_card")
    ) {
        Column(modifier = Modifier.padding(Spacing16)) {
            Text(
                text = stringResource(R.string.vitals_section_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(Spacing8))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing12),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget)
                    .clickable { onToggle(!enabled) }
                    .padding(vertical = Spacing4)
                    .testTag("settings_vitals_row")
            ) {
                Text(
                    text = stringResource(R.string.vitals_setting_enable),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    colors = appSwitchColors(),
                    thumbContent = appSwitchThumbContent(enabled),
                    modifier = Modifier.testTag("settings_vitals_switch")
                )
            }

            Spacer(modifier = Modifier.height(Spacing4))

            Text(
                text = stringResource(R.string.vitals_setting_explanation),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("settings_vitals_desc")
            )

            if (enabled) {
                when (bannerState) {
                    VitalsPermissionBannerState.DENIED_OPEN_SETTINGS -> {
                        Spacer(modifier = Modifier.height(Spacing12))
                        Text(
                            text = stringResource(R.string.vitals_permission_denied_instruction),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("settings_vitals_denied_instruction")
                        )
                        Spacer(modifier = Modifier.height(Spacing8))
                        OutlinedButton(
                            onClick = onOpenHealthConnect,
                            shape = CardShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MinTouchTarget)
                                .testTag("settings_vitals_open_hc_button")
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
                                .testTag("settings_vitals_grant_button")
                        ) {
                            Text(text = stringResource(R.string.vitals_action_grant_permissions))
                        }
                        Spacer(modifier = Modifier.height(Spacing4))
                        TextButton(
                            onClick = onOpenHealthConnect,
                            contentPadding = PaddingValues(horizontal = Spacing8, vertical = Spacing4),
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("settings_vitals_open_hc_button")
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
                            modifier = Modifier.testTag("settings_vitals_status_text")
                        )
                    }

                    VitalsPermissionBannerState.UPDATE_REQUIRED -> {
                        Spacer(modifier = Modifier.height(Spacing8))
                        Text(
                            text = stringResource(R.string.vitals_status_update_required),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("settings_vitals_status_text")
                        )
                        Spacer(modifier = Modifier.height(Spacing4))
                        TextButton(
                            onClick = onOpenHealthConnect,
                            contentPadding = PaddingValues(horizontal = Spacing8, vertical = Spacing4),
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("settings_vitals_open_hc_button")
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
                                .testTag("settings_vitals_open_hc_button")
                        ) {
                            Text(
                                text = stringResource(R.string.vitals_action_open_health_connect),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(Spacing4))
                TextButton(
                    onClick = onOpenHealthConnect,
                    contentPadding = PaddingValues(horizontal = Spacing8, vertical = Spacing4),
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .testTag("settings_vitals_open_hc_button")
                ) {
                    Text(
                        text = stringResource(R.string.vitals_action_open_health_connect),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = Spacing8)
            )

            Text(
                text = stringResource(R.string.vitals_temp_unit_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(Spacing4))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .testTag("settings_vitals_temp_unit_group")
            ) {
                VitalsUnitRadioRow(
                    label = stringResource(R.string.vitals_temp_unit_celsius),
                    selected = temperatureUnit == VitalsTempUnit.CELSIUS,
                    onClick = { onTemperatureUnitSelected(VitalsTempUnit.CELSIUS) },
                    testTag = "settings_vitals_temp_c"
                )
                VitalsUnitRadioRow(
                    label = stringResource(R.string.vitals_temp_unit_fahrenheit),
                    selected = temperatureUnit == VitalsTempUnit.FAHRENHEIT,
                    onClick = { onTemperatureUnitSelected(VitalsTempUnit.FAHRENHEIT) },
                    testTag = "settings_vitals_temp_f"
                )
            }

            Spacer(modifier = Modifier.height(Spacing8))

            Text(
                text = stringResource(R.string.vitals_glucose_unit_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(Spacing4))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .testTag("settings_vitals_glucose_unit_group")
            ) {
                VitalsUnitRadioRow(
                    label = stringResource(R.string.vitals_glucose_unit_mg_dl),
                    selected = bloodGlucoseUnit == VitalsGlucoseUnit.MG_DL,
                    onClick = { onBloodGlucoseUnitSelected(VitalsGlucoseUnit.MG_DL) },
                    testTag = "settings_vitals_glucose_mg_dl"
                )
                VitalsUnitRadioRow(
                    label = stringResource(R.string.vitals_glucose_unit_mmol_l),
                    selected = bloodGlucoseUnit == VitalsGlucoseUnit.MMOL_L,
                    onClick = { onBloodGlucoseUnitSelected(VitalsGlucoseUnit.MMOL_L) },
                    testTag = "settings_vitals_glucose_mmol_l"
                )
            }
        }
    }
}

@Composable
private fun VitalsUnitRadioRow(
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
