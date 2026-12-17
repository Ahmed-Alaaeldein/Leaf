package com.example.hydration.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import com.example.R
import com.example.settings.data.AppSettings
import com.example.settings.data.HydrationTargetMode
import com.example.settings.data.HydrationVolumeUnit
import com.example.ui.components.appSwitchColors
import com.example.ui.components.appSwitchThumbContent
import com.example.ui.theme.CardBorderWidth
import com.example.ui.theme.CardElevation
import com.example.ui.theme.CardShape
import com.example.ui.theme.LocalLeafTokens
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.Spacing12
import com.example.ui.theme.Spacing16
import com.example.ui.theme.Spacing4
import com.example.ui.theme.Spacing8
import com.example.ui.theme.leafCardBorder
import com.example.ui.theme.leafCardColors
import com.example.ui.theme.leafCardShape
import com.example.ui.theme.leafChipShape
import com.example.ui.theme.leafFilterChipBorder
import com.example.ui.theme.leafFilterChipColors
import com.example.ui.theme.leafPick
import com.example.ui.theme.leafTextFieldColors
import com.example.ui.theme.leafTextFieldShape

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HydrationSettingsCard(
    enabled: Boolean,
    mode: HydrationTargetMode,
    customTargetMl: Int,
    trainingExtraMl: Int,
    unit: HydrationVolumeUnit,
    onToggleEnabled: (Boolean) -> Unit,
    onModeSelected: (HydrationTargetMode) -> Unit,
    onCustomTargetMlChanged: (Int) -> Unit,
    onTrainingExtraMlChanged: (Int) -> Unit,
    onUnitSelected: (HydrationVolumeUnit) -> Unit,
    modifier: Modifier = Modifier
) {
    val unitLabel = stringResource(HydrationFormatting.unitLabelRes(unit))

    Card(
        shape = leafPick(CardShape) { leafCardShape() },
        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            leafCardColors()
        },
        border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) {
            leafCardBorder()
        },
        elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) {
            CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation)
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_hydration_card")
    ) {
        Column(modifier = Modifier.padding(Spacing16)) {
            Text(
                text = stringResource(R.string.hydration_settings_title),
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
                    .clickable(role = Role.Switch) { onToggleEnabled(!enabled) }
                    .padding(vertical = Spacing4)
                    .testTag("settings_hydration_enable_row")
            ) {
                Text(
                    text = stringResource(R.string.hydration_settings_enable),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    colors = appSwitchColors(),
                    thumbContent = appSwitchThumbContent(enabled),
                    modifier = Modifier.testTag("settings_hydration_enable_switch")
                )
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = Spacing8)
            )

            Text(
                text = stringResource(R.string.hydration_settings_mode_label),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(Spacing4))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing8),
                verticalArrangement = Arrangement.spacedBy(Spacing4),
                modifier = Modifier.fillMaxWidth()
            ) {
                val autoSelected = mode == HydrationTargetMode.AUTO
                FilterChip(
                    selected = autoSelected,
                    onClick = { onModeSelected(HydrationTargetMode.AUTO) },
                    label = { Text(stringResource(R.string.hydration_settings_mode_auto)) },
                    shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                    colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                    border = leafPick(
                        FilterChipDefaults.filterChipBorder(enabled = true, selected = autoSelected)
                    ) { leafFilterChipBorder(selected = autoSelected) },
                    modifier = Modifier
                        .defaultMinSize(minHeight = MinTouchTarget)
                        .testTag("settings_hydration_mode_auto")
                )
                val customSelected = mode == HydrationTargetMode.CUSTOM
                FilterChip(
                    selected = customSelected,
                    onClick = { onModeSelected(HydrationTargetMode.CUSTOM) },
                    label = { Text(stringResource(R.string.hydration_settings_mode_custom)) },
                    shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                    colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                    border = leafPick(
                        FilterChipDefaults.filterChipBorder(enabled = true, selected = customSelected)
                    ) { leafFilterChipBorder(selected = customSelected) },
                    modifier = Modifier
                        .defaultMinSize(minHeight = MinTouchTarget)
                        .testTag("settings_hydration_mode_custom")
                )
            }

            Spacer(modifier = Modifier.height(Spacing12))

            if (mode == HydrationTargetMode.CUSTOM) {
                var customText by remember {
                    mutableStateOf(HydrationFormatting.formatEditableValue(customTargetMl, unit))
                }
                var customError by remember { mutableStateOf(false) }

                LaunchedEffect(unit, customTargetMl) {
                    val parsedCurrent = HydrationFormatting.parseVolumeToMl(customText, unit)
                    if (parsedCurrent != customTargetMl && !customError) {
                        customText = HydrationFormatting.formatEditableValue(customTargetMl, unit)
                    }
                }
                LaunchedEffect(unit) {
                    customText = HydrationFormatting.formatEditableValue(customTargetMl, unit)
                    customError = false
                }

                val customMinStr = remember(unit, unitLabel) {
                    HydrationFormatting.formatBoundForError(
                        ml = AppSettings.HYDRATION_CUSTOM_TARGET_MIN_ML,
                        unit = unit,
                        unitLabel = unitLabel
                    )
                }
                val customMaxStr = remember(unit, unitLabel) {
                    HydrationFormatting.formatBoundForError(
                        ml = AppSettings.HYDRATION_CUSTOM_TARGET_MAX_ML,
                        unit = unit,
                        unitLabel = unitLabel
                    )
                }

                OutlinedTextField(
                    value = customText,
                    onValueChange = { updated ->
                        customText = updated
                        val parsedMl = HydrationFormatting.parseVolumeToMl(updated, unit)
                        if (parsedMl != null &&
                            parsedMl in AppSettings.HYDRATION_CUSTOM_TARGET_MIN_ML..AppSettings.HYDRATION_CUSTOM_TARGET_MAX_ML
                        ) {
                            customError = false
                            onCustomTargetMlChanged(parsedMl)
                        } else {
                            customError = true
                        }
                    },
                    label = { Text(stringResource(R.string.hydration_settings_custom_label)) },
                    suffix = { Text(unitLabel) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (unit == HydrationVolumeUnit.ML) {
                            KeyboardType.Number
                        } else {
                            KeyboardType.Decimal
                        }
                    ),
                    singleLine = true,
                    isError = customError,
                    supportingText = if (customError) {
                        {
                            Text(
                                text = stringResource(
                                    R.string.hydration_error_invalid_amount,
                                    customMinStr,
                                    customMaxStr
                                ),
                                modifier = Modifier.testTag("settings_hydration_custom_error")
                            )
                        }
                    } else null,
                    shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                    colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_hydration_custom_input")
                )
            } else {
                var extraText by remember {
                    mutableStateOf(HydrationFormatting.formatEditableValue(trainingExtraMl, unit))
                }
                var extraError by remember { mutableStateOf(false) }

                LaunchedEffect(unit, trainingExtraMl) {
                    val parsedCurrent = HydrationFormatting.parseVolumeToMl(extraText, unit)
                    val parsedClamped = parsedCurrent?.let { AppSettings.normalizeHydrationTrainingExtraMl(it) }
                    if (parsedClamped != trainingExtraMl && !extraError) {
                        extraText = HydrationFormatting.formatEditableValue(trainingExtraMl, unit)
                    }
                }
                LaunchedEffect(unit) {
                    extraText = HydrationFormatting.formatEditableValue(trainingExtraMl, unit)
                    extraError = false
                }

                val extraMinStr = remember(unit, unitLabel) {
                    HydrationFormatting.formatBoundForError(
                        ml = AppSettings.HYDRATION_TRAINING_EXTRA_MIN_ML,
                        unit = unit,
                        unitLabel = unitLabel
                    )
                }
                val extraMaxStr = remember(unit, unitLabel) {
                    HydrationFormatting.formatBoundForError(
                        ml = AppSettings.HYDRATION_TRAINING_EXTRA_MAX_ML,
                        unit = unit,
                        unitLabel = unitLabel
                    )
                }

                OutlinedTextField(
                    value = extraText,
                    onValueChange = { updated ->
                        extraText = updated
                        val parsedMl = HydrationFormatting.parseVolumeToMl(updated, unit)
                        if (parsedMl != null) {
                            extraError = false
                            val clamped = AppSettings.normalizeHydrationTrainingExtraMl(parsedMl)
                            onTrainingExtraMlChanged(clamped)
                        } else {
                            extraError = true
                        }
                    },
                    label = { Text(stringResource(R.string.hydration_settings_extra_label)) },
                    suffix = { Text(unitLabel) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (unit == HydrationVolumeUnit.ML) {
                            KeyboardType.Number
                        } else {
                            KeyboardType.Decimal
                        }
                    ),
                    singleLine = true,
                    isError = extraError,
                    supportingText = if (extraError) {
                        {
                            Text(
                                text = stringResource(
                                    R.string.hydration_error_invalid_amount,
                                    extraMinStr,
                                    extraMaxStr
                                ),
                                modifier = Modifier.testTag("settings_hydration_extra_error")
                            )
                        }
                    } else null,
                    shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                    colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focusState ->
                            if (!focusState.isFocused) {
                                extraText = HydrationFormatting.formatEditableValue(trainingExtraMl, unit)
                                extraError = false
                            }
                        }
                        .testTag("settings_hydration_extra_input")
                )
            }

            Spacer(modifier = Modifier.height(Spacing12))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(Spacing8))

            Text(
                text = stringResource(R.string.hydration_settings_unit_label),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(Spacing4))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing8),
                verticalArrangement = Arrangement.spacedBy(Spacing4),
                modifier = Modifier.fillMaxWidth()
            ) {
                val mlSelected = unit == HydrationVolumeUnit.ML
                FilterChip(
                    selected = mlSelected,
                    onClick = { onUnitSelected(HydrationVolumeUnit.ML) },
                    label = { Text(stringResource(R.string.hydration_unit_ml)) },
                    shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                    colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                    border = leafPick(
                        FilterChipDefaults.filterChipBorder(enabled = true, selected = mlSelected)
                    ) { leafFilterChipBorder(selected = mlSelected) },
                    modifier = Modifier
                        .defaultMinSize(minHeight = MinTouchTarget)
                        .testTag("settings_hydration_unit_ml")
                )
                val flOzSelected = unit == HydrationVolumeUnit.FL_OZ
                FilterChip(
                    selected = flOzSelected,
                    onClick = { onUnitSelected(HydrationVolumeUnit.FL_OZ) },
                    label = { Text(stringResource(R.string.hydration_unit_fl_oz)) },
                    shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                    colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                    border = leafPick(
                        FilterChipDefaults.filterChipBorder(enabled = true, selected = flOzSelected)
                    ) { leafFilterChipBorder(selected = flOzSelected) },
                    modifier = Modifier
                        .defaultMinSize(minHeight = MinTouchTarget)
                        .testTag("settings_hydration_unit_fl_oz")
                )
            }

            Spacer(modifier = Modifier.height(Spacing12))

            Text(
                text = stringResource(R.string.hydration_settings_source_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("settings_hydration_source_note")
            )
        }
    }
}
