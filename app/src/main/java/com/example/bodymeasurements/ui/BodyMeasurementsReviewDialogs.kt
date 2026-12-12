package com.example.bodymeasurements.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.bodymeasurements.domain.BodyMeasurementFormatting
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.bodymeasurements.domain.MeasurementDisplayUnitConfig
import com.example.bodymeasurements.domain.WeightConflictChoice
import com.example.settings.domain.WeightUnit
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.leafButtonShape
import com.example.ui.theme.leafDialogContainerColor
import com.example.ui.theme.leafDialogShape
import com.example.ui.theme.leafPick
import com.example.ui.theme.leafPrimaryButtonColors
import com.example.weight.domain.ProfileWeightPrompt
import com.example.weight.domain.WeightFormatter
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun UnusualAdoptConfirmDialog(
    record: BodyMeasurementRecord,
    unitConfig: MeasurementDisplayUnitConfig,
    onConfirmAdoptAnyway: () -> Unit,
    onDismiss: () -> Unit
) {
    val ftLabel = stringResource(R.string.body_meas_unit_ft)
    val inLabel = stringResource(R.string.body_meas_unit_in)
    val metricName = stringResource(BodyMeasurementFormatting.metricNameResId(record.metricType))
    val unitLabel = stringResource(BodyMeasurementFormatting.unitResId(record.metricType, unitConfig))
    val formattedValue = BodyMeasurementFormatting.formatDisplayValue(
        metricType = record.metricType,
        canonicalValue = record.valueCanonical,
        unitConfig = unitConfig,
        unitLabel = unitLabel,
        ftLabel = ftLabel,
        inLabel = inLabel
    )
    val range = BodyMeasurementFormatting.formatBoundsRange(
        metricType = record.metricType,
        unitConfig = unitConfig,
        impossibleBounds = false,
        ftLabel = ftLabel,
        inLabel = inLabel
    )
    val maxWithUnit = when {
        range.unitResId == null -> range.maxText
        record.metricType == BodyMeasurementMetricType.BODY_FAT -> "${range.maxText}%"
        else -> "${range.maxText} ${stringResource(range.unitResId)}"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = leafPick(AlertDialogDefaults.shape) { leafDialogShape() },
        containerColor = leafPick(AlertDialogDefaults.containerColor) { leafDialogContainerColor() },
        modifier = Modifier.testTag("body_meas_unusual_adopt_dialog"),
        title = { Text(text = stringResource(R.string.body_meas_unusual_adopt_title)) },
        text = {
            Text(
                text = stringResource(
                    R.string.body_meas_unusual_adopt_body,
                    metricName,
                    formattedValue,
                    range.minText,
                    maxWithUnit
                )
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmAdoptAnyway,
                shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                modifier = Modifier
                    .heightIn(min = MinTouchTarget)
                    .testTag("body_meas_adopt_anyway_button")
            ) {
                Text(text = stringResource(R.string.body_meas_action_adopt_anyway))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = MinTouchTarget)
                    .testTag("body_meas_adopt_unusual_cancel_button")
            ) {
                Text(text = stringResource(R.string.body_meas_action_cancel))
            }
        }
    )
}

@Composable
internal fun BodyMeasurementWeightConflictDialog(
    conflict: BodyMeasurementWeightConflictState,
    weightUnit: WeightUnit,
    dateFormatter: DateTimeFormatter,
    onResolve: (WeightConflictChoice) -> Unit,
    onDismiss: () -> Unit
) {
    val unitLabel = stringResource(if (weightUnit == WeightUnit.KG) R.string.unit_kg else R.string.unit_lb)
    val existingStr = "${WeightFormatter.formatWeightNumber(conflict.existingEntry.weightKg, weightUnit)} $unitLabel"
    val importedStr = "${WeightFormatter.formatWeightNumber(conflict.importedRecord.valueCanonical, weightUnit)} $unitLabel"
    val dateStr = LocalDate.ofEpochDay(conflict.existingEntry.date).format(dateFormatter)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = leafPick(AlertDialogDefaults.shape) { leafDialogShape() },
        containerColor = leafPick(AlertDialogDefaults.containerColor) { leafDialogContainerColor() },
        modifier = Modifier.testTag("body_meas_weight_conflict_dialog"),
        title = { Text(text = stringResource(R.string.body_meas_weight_conflict_title)) },
        text = {
            Text(
                text = stringResource(
                    R.string.body_meas_weight_conflict_body,
                    existingStr,
                    dateStr,
                    importedStr
                )
            )
        },
        confirmButton = {
            Button(
                onClick = { onResolve(WeightConflictChoice.REPLACE) },
                shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                modifier = Modifier
                    .heightIn(min = MinTouchTarget)
                    .testTag("body_meas_conflict_replace_button")
            ) {
                Text(text = stringResource(R.string.body_meas_weight_conflict_replace))
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onResolve(WeightConflictChoice.KEEP_EXISTING) },
                modifier = Modifier
                    .heightIn(min = MinTouchTarget)
                    .testTag("body_meas_conflict_keep_button")
            ) {
                Text(text = stringResource(R.string.body_meas_weight_conflict_keep))
            }
        }
    )
}

/**
 * Mirrors `ProfileWeightLinkDialog` in `WeightLogScreen.kt:658-752`
 * (which is `private` and left untouched per the Part 3 stop rule on `weight/`),
 * reusing the exact `ProfileWeightPrompt`, `WeightFormatter`, and `weight_dialog_profile_*` strings.
 */
@Composable
internal fun BodyMeasurementProfileWeightLinkDialog(
    prompt: ProfileWeightPrompt,
    weightUnit: WeightUnit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val unitLabel = stringResource(
        if (weightUnit == WeightUnit.KG) R.string.unit_kg else R.string.unit_lb
    )
    val weightStr = WeightFormatter.formatWeightNumber(prompt.newWeightKg, weightUnit)

    val titleRes = if (prompt.isInitialSave) {
        R.string.weight_dialog_profile_title_initial
    } else {
        R.string.weight_dialog_profile_title
    }
    val bodyText = when {
        prompt.isInitialSave && prompt.showKcalLine && prompt.calculatedNewTargetKcal != null ->
            stringResource(
                R.string.weight_dialog_profile_save_kcal,
                weightStr,
                unitLabel,
                prompt.calculatedNewTargetKcal
            )
        prompt.isInitialSave ->
            stringResource(
                R.string.weight_dialog_profile_save_only,
                weightStr,
                unitLabel
            )
        prompt.showKcalLine && prompt.storedTargetKcal != null && prompt.calculatedNewTargetKcal != null ->
            stringResource(
                R.string.weight_dialog_profile_update_kcal,
                weightStr,
                unitLabel,
                prompt.storedTargetKcal,
                prompt.calculatedNewTargetKcal
            )
        else ->
            stringResource(
                R.string.weight_dialog_profile_update_only,
                weightStr,
                unitLabel
            )
    }
    val confirmRes = if (prompt.isInitialSave) {
        R.string.weight_dialog_profile_confirm_save
    } else {
        R.string.weight_dialog_profile_confirm_update
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = leafPick(AlertDialogDefaults.shape) { leafDialogShape() },
        containerColor = leafPick(AlertDialogDefaults.containerColor) { leafDialogContainerColor() },
        modifier = Modifier.testTag("body_meas_profile_weight_link_dialog"),
        title = { Text(text = stringResource(titleRes), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(text = bodyText, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                modifier = Modifier
                    .heightIn(min = MinTouchTarget)
                    .testTag("body_meas_profile_weight_confirm_button")
            ) {
                Text(text = stringResource(confirmRes))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = MinTouchTarget)
                    .testTag("body_meas_profile_weight_dismiss_button")
            ) {
                Text(text = stringResource(R.string.weight_dialog_profile_dismiss))
            }
        }
    )
}

@Composable
internal fun BodyMeasurementDeleteConfirmDialog(
    record: BodyMeasurementRecord,
    unitConfig: MeasurementDisplayUnitConfig,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val ftLabel = stringResource(R.string.body_meas_unit_ft)
    val inLabel = stringResource(R.string.body_meas_unit_in)
    val metricName = stringResource(BodyMeasurementFormatting.metricNameResId(record.metricType))
    val unitLabel = stringResource(BodyMeasurementFormatting.unitResId(record.metricType, unitConfig))
    val valueText = BodyMeasurementFormatting.formatDisplayValue(
        metricType = record.metricType,
        canonicalValue = record.valueCanonical,
        unitConfig = unitConfig,
        unitLabel = unitLabel,
        ftLabel = ftLabel,
        inLabel = inLabel
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = leafPick(AlertDialogDefaults.shape) { leafDialogShape() },
        containerColor = leafPick(AlertDialogDefaults.containerColor) { leafDialogContainerColor() },
        modifier = Modifier.testTag("body_meas_delete_confirm_dialog"),
        title = { Text(text = stringResource(R.string.body_meas_delete_confirm_title)) },
        text = {
            Text(text = stringResource(R.string.body_meas_delete_confirm_body, metricName, valueText))
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                modifier = Modifier
                    .heightIn(min = MinTouchTarget)
                    .testTag("body_meas_delete_confirm_button")
            ) {
                Text(text = stringResource(R.string.body_meas_action_delete))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = MinTouchTarget)
                    .testTag("body_meas_delete_cancel_button")
            ) {
                Text(text = stringResource(R.string.body_meas_action_cancel))
            }
        }
    )
}
