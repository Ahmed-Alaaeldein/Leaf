package com.example.bodymeasurements.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.bodymeasurements.domain.BodyMeasurementFormatting
import com.example.bodymeasurements.domain.BodyMeasurementInputError
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementValidator
import com.example.bodymeasurements.domain.MeasurementDisplayUnitConfig
import com.example.settings.domain.HeightUnit
import com.example.ui.theme.CardBorderWidth
import com.example.ui.theme.CardShape
import com.example.ui.theme.LocalLeafTokens
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.Spacing12
import com.example.ui.theme.Spacing16
import com.example.ui.theme.Spacing6
import com.example.ui.theme.Spacing8
import com.example.ui.theme.leafButtonShape
import com.example.ui.theme.leafCardBorder
import com.example.ui.theme.leafChipShape
import com.example.ui.theme.leafDialogContainerColor
import com.example.ui.theme.leafDialogShape
import com.example.ui.theme.leafFilterChipBorder
import com.example.ui.theme.leafFilterChipColors
import com.example.ui.theme.leafOutlinedButtonBorder
import com.example.ui.theme.leafOutlinedButtonColors
import com.example.ui.theme.leafPick
import com.example.ui.theme.leafPrimaryButtonColors
import com.example.ui.theme.leafTextFieldColors
import com.example.ui.theme.leafTextFieldShape
import com.example.util.PinnedLocaleFormatters
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BodyMeasurementsManualEntryDialog(
    dialogState: ManualEntryDialogState,
    availableMetrics: List<BodyMeasurementMetricType>,
    unitConfig: MeasurementDisplayUnitConfig,
    todayEpochDay: Long,
    dateFormatter: DateTimeFormatter,
    onSelectMetric: (BodyMeasurementMetricType) -> Unit,
    onValueChanged: (String) -> Unit,
    onFeetChanged: (String) -> Unit,
    onInchesChanged: (String) -> Unit,
    onDateSelected: (Long) -> Unit,
    onSourceLabelChanged: (String) -> Unit,
    onNoteChanged: (String) -> Unit,
    onSaveClick: () -> Unit,
    onDismiss: () -> Unit,
    onOpenWeightLog: () -> Unit
) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    val ftLabel = stringResource(R.string.body_meas_unit_ft)
    val inLabel = stringResource(R.string.body_meas_unit_in)
    val unitLabel = stringResource(BodyMeasurementFormatting.unitResId(dialogState.selectedMetric, unitConfig))
    val selectedDateStr = LocalDate.ofEpochDay(dialogState.selectedEpochDay).format(dateFormatter)

    val errorMessage: String? = when (dialogState.inputError) {
        BodyMeasurementInputError.EMPTY -> stringResource(R.string.body_meas_error_empty)
        BodyMeasurementInputError.INVALID_NUMBER -> stringResource(R.string.body_meas_error_invalid_number)
        BodyMeasurementInputError.FUTURE_DATE -> stringResource(R.string.body_meas_error_future_date)
        BodyMeasurementInputError.IMPOSSIBLE_RANGE -> {
            val range = BodyMeasurementFormatting.formatBoundsRange(
                metricType = dialogState.selectedMetric,
                unitConfig = unitConfig,
                impossibleBounds = true,
                ftLabel = ftLabel,
                inLabel = inLabel
            )
            if (range.unitResId == null) {
                stringResource(R.string.body_meas_error_impossible_range_no_unit, range.minText, range.maxText)
            } else {
                stringResource(
                    R.string.body_meas_error_impossible_range,
                    range.minText,
                    range.maxText,
                    stringResource(range.unitResId)
                )
            }
        }
        null -> null
    }

    val hintMessage: String? = dialogState.unitMixupHint?.let {
        stringResource(BodyMeasurementFormatting.unitMixupHintResId(it))
    }

    if (showDatePicker) {
        BodyMeasurementUtcDatePickerDialog(
            initialDate = LocalDate.ofEpochDay(dialogState.selectedEpochDay),
            todayEpochDay = todayEpochDay,
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                onDateSelected(picked.toEpochDay())
                showDatePicker = false
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = leafPick(CardShape) { leafDialogShape() },
            color = leafPick(MaterialTheme.colorScheme.surface) { leafDialogContainerColor() },
            tonalElevation = leafPick(Spacing6) { LocalLeafTokens.current.cardElevation },
            border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
            modifier = Modifier
                .padding(Spacing16)
                .fillMaxWidth()
                .widthIn(max = 540.dp)
                .testTag("body_meas_manual_entry_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing12),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing16)
            ) {
                Text(
                    text = stringResource(R.string.body_meas_log_action),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = stringResource(R.string.body_meas_field_metric),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing8),
                    verticalArrangement = Arrangement.spacedBy(Spacing8),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    availableMetrics.forEach { metric ->
                        val selected = dialogState.selectedMetric == metric
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectMetric(metric) },
                            label = {
                                Text(
                                    text = stringResource(BodyMeasurementFormatting.metricNameResId(metric)),
                                    softWrap = true
                                )
                            },
                            shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                            colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                            border = leafPick(
                                FilterChipDefaults.filterChipBorder(enabled = true, selected = selected)
                            ) { leafFilterChipBorder(selected) },
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("body_meas_manual_metric_${metric.dbKey}")
                        )
                    }
                }

                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenWeightLog()
                    },
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .testTag("body_meas_manual_weight_redirect")
                ) {
                    Text(text = stringResource(R.string.body_meas_weight_redirect_note))
                }

                if (dialogState.selectedMetric == BodyMeasurementMetricType.HEIGHT &&
                    unitConfig.heightUnit == HeightUnit.FT_IN
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val useStacked = LocalDensity.current.fontScale >= 1.4f || maxWidth < 250.dp
                        if (useStacked) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(Spacing8),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = dialogState.feetInput,
                                    onValueChange = onFeetChanged,
                                    label = { Text(stringResource(R.string.body_meas_field_feet)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    isError = errorMessage != null,
                                    singleLine = true,
                                    shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                                    colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("body_meas_manual_feet_field")
                                )
                                OutlinedTextField(
                                    value = dialogState.inchesInput,
                                    onValueChange = onInchesChanged,
                                    label = { Text(stringResource(R.string.body_meas_field_inches)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    isError = errorMessage != null,
                                    singleLine = true,
                                    shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                                    colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("body_meas_manual_inches_field")
                                )
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(Spacing8),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = dialogState.feetInput,
                                    onValueChange = onFeetChanged,
                                    label = { Text(stringResource(R.string.body_meas_field_feet)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    isError = errorMessage != null,
                                    singleLine = true,
                                    shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                                    colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("body_meas_manual_feet_field")
                                )
                                OutlinedTextField(
                                    value = dialogState.inchesInput,
                                    onValueChange = onInchesChanged,
                                    label = { Text(stringResource(R.string.body_meas_field_inches)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    isError = errorMessage != null,
                                    singleLine = true,
                                    shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                                    colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("body_meas_manual_inches_field")
                                )
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = dialogState.valueInput,
                        onValueChange = onValueChanged,
                        label = {
                            Text(
                                stringResource(
                                    R.string.format_label_with_unit,
                                    stringResource(R.string.body_meas_field_value),
                                    unitLabel
                                )
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = errorMessage != null,
                        singleLine = true,
                        shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                        colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("body_meas_manual_value_field")
                    )
                }

                if (dialogState.selectedMetric == BodyMeasurementMetricType.VISCERAL_FAT_LEVEL) {
                    Text(
                        text = stringResource(R.string.body_meas_visceral_fat_helper),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("body_meas_manual_visceral_helper")
                    )
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("body_meas_manual_error_text")
                    )
                }
                if (hintMessage != null) {
                    Text(
                        text = hintMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("body_meas_manual_mixup_hint")
                    )
                }

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                    colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                    border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MinTouchTarget)
                        .testTag("body_meas_manual_date_button")
                ) {
                    Icon(imageVector = Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(Spacing8))
                    Text(text = "${stringResource(R.string.body_meas_field_date)}: $selectedDateStr")
                }

                if (dialogState.dateError == BodyMeasurementInputError.FUTURE_DATE) {
                    Text(
                        text = stringResource(R.string.body_meas_error_future_date),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("body_meas_manual_date_error_text")
                    )
                }

                OutlinedTextField(
                    value = dialogState.sourceLabelInput,
                    onValueChange = onSourceLabelChanged,
                    label = { Text(stringResource(R.string.body_meas_field_source)) },
                    placeholder = { Text(stringResource(R.string.body_meas_source_label_hint)) },
                    singleLine = true,
                    shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                    colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("body_meas_manual_source_field")
                )

                OutlinedTextField(
                    value = dialogState.noteInput,
                    onValueChange = onNoteChanged,
                    label = { Text(stringResource(R.string.body_meas_field_note)) },
                    placeholder = { Text(stringResource(R.string.body_meas_note_hint)) },
                    supportingText = {
                        Text(
                            text = "${PinnedLocaleFormatters.formatInteger(dialogState.noteInput.length)}/${
                                PinnedLocaleFormatters.formatInteger(BodyMeasurementValidator.MAX_NOTE_LENGTH)
                            }"
                        )
                    },
                    maxLines = 2,
                    shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                    colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("body_meas_manual_note_field")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing8),
                    verticalArrangement = Arrangement.spacedBy(Spacing8),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .testTag("body_meas_manual_cancel_button")
                    ) {
                        Text(text = stringResource(R.string.body_meas_action_cancel))
                    }
                    Button(
                        onClick = onSaveClick,
                        shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                        colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .testTag("body_meas_manual_save_button")
                    ) {
                        Text(text = stringResource(R.string.body_meas_action_save))
                    }
                }
            }
        }
    }
}

@Composable
internal fun ManualUnusualSaveConfirmDialog(
    metricType: BodyMeasurementMetricType,
    unitConfig: MeasurementDisplayUnitConfig,
    onConfirmSaveAnyway: () -> Unit,
    onDismiss: () -> Unit
) {
    val ftLabel = stringResource(R.string.body_meas_unit_ft)
    val inLabel = stringResource(R.string.body_meas_unit_in)
    val range = BodyMeasurementFormatting.formatBoundsRange(
        metricType = metricType,
        unitConfig = unitConfig,
        impossibleBounds = false,
        ftLabel = ftLabel,
        inLabel = inLabel
    )
    val body = if (range.unitResId == null) {
        stringResource(R.string.body_meas_warning_unusual_range_no_unit, range.minText, range.maxText)
    } else {
        stringResource(
            R.string.body_meas_warning_unusual_range,
            range.minText,
            range.maxText,
            stringResource(range.unitResId)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = leafPick(AlertDialogDefaults.shape) { leafDialogShape() },
        containerColor = leafPick(AlertDialogDefaults.containerColor) { leafDialogContainerColor() },
        modifier = Modifier.testTag("body_meas_manual_unusual_dialog"),
        title = { Text(text = stringResource(R.string.body_meas_warning_unusual_title)) },
        text = { Text(text = body) },
        confirmButton = {
            Button(
                onClick = onConfirmSaveAnyway,
                shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                modifier = Modifier
                    .heightIn(min = MinTouchTarget)
                    .testTag("body_meas_manual_save_anyway_button")
            ) {
                Text(text = stringResource(R.string.body_meas_action_save_anyway))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = MinTouchTarget)
                    .testTag("body_meas_manual_unusual_cancel_button")
            ) {
                Text(text = stringResource(R.string.body_meas_action_cancel))
            }
        }
    )
}

