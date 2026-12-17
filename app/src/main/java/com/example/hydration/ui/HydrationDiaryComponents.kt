package com.example.hydration.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.hydration.data.WaterLogEntity
import com.example.hydration.data.WaterLogValidation
import com.example.hydration.domain.HydrationState
import com.example.settings.data.HydrationTargetMode
import com.example.settings.data.HydrationVolumeUnit
import com.example.ui.theme.DividerThickness
import com.example.ui.theme.LocalLeafTokens
import com.example.ui.theme.LocalMacroColors
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.Spacing12
import com.example.ui.theme.Spacing16
import com.example.ui.theme.Spacing24
import com.example.ui.theme.Spacing4
import com.example.ui.theme.Spacing8
import com.example.ui.theme.leafButtonShape
import com.example.ui.theme.leafCardBorder
import com.example.ui.theme.leafCardColors
import com.example.ui.theme.leafCardShape
import com.example.ui.theme.leafDialogContainerColor
import com.example.ui.theme.leafDialogShape
import com.example.ui.theme.leafOutlinedButtonBorder
import com.example.ui.theme.leafOutlinedButtonColors
import com.example.ui.theme.leafPick
import com.example.ui.theme.leafPrimaryButtonColors
import com.example.ui.theme.leafProgressShape
import com.example.ui.theme.leafProgressTrackColor
import com.example.ui.theme.leafTextFieldColors
import com.example.ui.theme.leafTextFieldShape

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HydrationDiaryCard(
    state: HydrationState.Enabled,
    onQuickAdd: (Int) -> Unit,
    onOpenCustomDialog: () -> Unit,
    onOpenDetailSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val leafTokens = LocalLeafTokens.current
    val isEditorial = leafTokens.isEditorial
    val unitLabel = stringResource(HydrationFormatting.unitLabelRes(state.unit))
    val loggedText = HydrationFormatting.formatVolume(state.progress.loggedMl, state.unit, unitLabel)
    val targetText = HydrationFormatting.formatVolume(state.progress.targetMl, state.unit, unitLabel)

    Card(
        shape = leafCardShape(),
        colors = leafCardColors(),
        border = leafCardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = leafTokens.cardElevation),
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                role = Role.Button,
                onClick = onOpenDetailSheet
            )
            .testTag("diary_hydration_card")
    ) {
        Column(modifier = Modifier.padding(Spacing16)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.hydration_card_title),
                    style = if (isEditorial) {
                        MaterialTheme.typography.headlineSmall
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(Spacing8))
                Text(
                    text = stringResource(R.string.hydration_progress_format, loggedText, targetText),
                    style = if (isEditorial) leafTokens.monoMd else MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("hydration_progress_text")
                )
            }

            Spacer(modifier = Modifier.height(Spacing8))

            val fraction = (state.progress.percent / 100f).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { fraction },
                color = MaterialTheme.colorScheme.primary,
                trackColor = leafPick(LocalMacroColors.current.calorieTrack) { leafProgressTrackColor() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(leafPick(CircleShape) { leafProgressShape() })
                    .testTag("hydration_progress_bar")
            )

            Spacer(modifier = Modifier.height(Spacing8))

            val remainingLabel = if (state.progress.remainingMl == 0) {
                stringResource(R.string.hydration_goal_reached)
            } else {
                val remText = HydrationFormatting.formatVolume(
                    ml = state.progress.remainingMl,
                    unit = state.unit,
                    unitLabel = unitLabel
                )
                stringResource(R.string.hydration_remaining_format, remText)
            }
            Text(
                text = remainingLabel,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.progress.remainingMl == 0) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.testTag("hydration_remaining_text")
            )

            Spacer(modifier = Modifier.height(Spacing12))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing8),
                verticalArrangement = Arrangement.spacedBy(Spacing8),
                modifier = Modifier.fillMaxWidth()
            ) {
                state.presets.forEach { preset ->
                    OutlinedButton(
                        onClick = { onQuickAdd(preset.amountMl) },
                        shape = leafPick(ButtonDefaults.outlinedShape) { leafButtonShape() },
                        colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                        border = leafPick(ButtonDefaults.outlinedButtonBorder(enabled = true)) {
                            leafOutlinedButtonBorder()
                        },
                        contentPadding = PaddingValues(horizontal = Spacing12, vertical = Spacing8),
                        modifier = Modifier
                            .defaultMinSize(minWidth = MinTouchTarget, minHeight = MinTouchTarget)
                            .testTag("hydration_quick_add_${preset.amountMl}")
                    ) {
                        Text(
                            text = HydrationFormatting.formatPresetButtonLabel(preset, unitLabel),
                            maxLines = 1
                        )
                    }
                }

                TextButton(
                    onClick = onOpenCustomDialog,
                    shape = leafPick(ButtonDefaults.textShape) { leafButtonShape() },
                    modifier = Modifier
                        .defaultMinSize(minWidth = MinTouchTarget, minHeight = MinTouchTarget)
                        .testTag("hydration_add_custom_button")
                ) {
                    Text(
                        text = stringResource(R.string.hydration_add_custom),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun AddWaterAmountDialog(
    unit: HydrationVolumeUnit,
    onDismiss: () -> Unit,
    onConfirmMl: (Int) -> Unit
) {
    val unitLabel = stringResource(HydrationFormatting.unitLabelRes(unit))
    val minStr = remember(unit, unitLabel) {
        HydrationFormatting.formatBoundForError(
            ml = WaterLogValidation.MIN_AMOUNT_ML,
            unit = unit,
            unitLabel = unitLabel,
            isWaterLogMin = true
        )
    }
    val maxStr = remember(unit, unitLabel) {
        HydrationFormatting.formatBoundForError(
            ml = WaterLogValidation.MAX_AMOUNT_ML,
            unit = unit,
            unitLabel = unitLabel
        )
    }

    var text by rememberSaveable(unit) { mutableStateOf("") }
    var showError by rememberSaveable(unit) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = leafDialogShape(),
        containerColor = leafDialogContainerColor(),
        title = {
            Text(
                text = stringResource(R.string.hydration_add_custom),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { updated ->
                        text = updated
                        if (showError) showError = false
                    },
                    label = { Text(unitLabel) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (unit == HydrationVolumeUnit.ML) {
                            KeyboardType.Number
                        } else {
                            KeyboardType.Decimal
                        }
                    ),
                    singleLine = true,
                    isError = showError,
                    supportingText = if (showError) {
                        {
                            Text(
                                text = stringResource(
                                    R.string.hydration_error_invalid_amount,
                                    minStr,
                                    maxStr
                                ),
                                modifier = Modifier.testTag("hydration_custom_amount_error")
                            )
                        }
                    } else null,
                    shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                    colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hydration_custom_amount_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ml = HydrationFormatting.parseVolumeToMl(text, unit)
                    if (ml == null || ml !in WaterLogValidation.MIN_AMOUNT_ML..WaterLogValidation.MAX_AMOUNT_ML) {
                        showError = true
                    } else {
                        onConfirmMl(ml)
                    }
                },
                shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                modifier = Modifier
                    .defaultMinSize(minHeight = MinTouchTarget)
                    .testTag("hydration_custom_amount_confirm")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = MinTouchTarget)
                    .testTag("hydration_custom_amount_cancel")
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HydrationDetailSheet(
    state: HydrationState.Enabled,
    entries: List<WaterLogEntity>,
    onDeleteEntry: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val unitLabel = stringResource(HydrationFormatting.unitLabelRes(state.unit))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = leafDialogShape(),
        containerColor = leafDialogContainerColor(),
        modifier = Modifier.testTag("hydration_detail_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing16)
                .padding(bottom = Spacing24)
        ) {
            Text(
                text = stringResource(R.string.hydration_log_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("hydration_log_title")
            )

            Spacer(modifier = Modifier.height(Spacing12))

            if (entries.isEmpty()) {
                Text(
                    text = stringResource(R.string.hydration_log_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(vertical = Spacing8)
                        .testTag("hydration_log_empty")
                )
            } else {
                entries.forEachIndexed { index, entry ->
                    if (index > 0) {
                        HorizontalDivider(
                            thickness = DividerThickness,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                    val formattedTime = HydrationFormatting.formatEntryTime(entry.loggedAt)
                    val formattedAmount = HydrationFormatting.formatVolume(
                        ml = entry.amountMl,
                        unit = state.unit,
                        unitLabel = unitLabel
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = Spacing4)
                            .testTag("hydration_log_entry_${entry.id}")
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formattedAmount,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.hydration_entry_time_format, formattedTime),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(Spacing8))
                        IconButton(
                            onClick = { onDeleteEntry(entry.id) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(MinTouchTarget)
                                .testTag("hydration_delete_entry_${entry.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(R.string.hydration_delete_entry),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing16))
            HorizontalDivider(
                thickness = DividerThickness,
                color = MaterialTheme.colorScheme.outlineVariant
            )
            Spacer(modifier = Modifier.height(Spacing16))

            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing8),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hydration_breakdown_section")
            ) {
                Text(
                    text = stringResource(R.string.hydration_target_breakdown_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                if (state.target.mode == HydrationTargetMode.CUSTOM) {
                    Text(
                        text = stringResource(R.string.hydration_target_custom_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("hydration_breakdown_custom_note")
                    )
                } else {
                    state.target.referenceMl?.let { refMl ->
                        val refText = HydrationFormatting.formatVolume(
                            ml = refMl,
                            unit = state.unit,
                            unitLabel = unitLabel
                        )
                        Text(
                            text = stringResource(R.string.hydration_target_reference_format, refText),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("hydration_breakdown_reference")
                        )
                    }

                    val foodText = HydrationFormatting.formatVolume(
                        ml = state.target.foodWaterMl,
                        unit = state.unit,
                        unitLabel = unitLabel
                    )
                    Text(
                        text = stringResource(R.string.hydration_target_food_format, foodText),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("hydration_breakdown_food")
                    )

                    if (state.isTrainingDay) {
                        val extraText = HydrationFormatting.formatVolume(
                            ml = state.target.trainingExtraMl,
                            unit = state.unit,
                            unitLabel = unitLabel
                        )
                        Text(
                            text = stringResource(R.string.hydration_target_training_format, extraText),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("hydration_breakdown_training")
                        )
                    }

                    if (state.target.usedFloor) {
                        Text(
                            text = stringResource(R.string.hydration_target_floor_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("hydration_breakdown_floor_note")
                        )
                    }

                    if (state.target.isEstimate) {
                        Text(
                            text = stringResource(R.string.hydration_target_estimate_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("hydration_breakdown_estimate_note")
                        )
                    }
                }
            }
        }
    }
}
