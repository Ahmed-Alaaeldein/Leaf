package com.example.bodymeasurements.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.CardBorderWidth
import com.example.ui.theme.CardShape
import com.example.ui.theme.LocalLeafTokens
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.Spacing12
import com.example.ui.theme.Spacing16
import com.example.ui.theme.Spacing4
import com.example.ui.theme.Spacing6
import com.example.ui.theme.Spacing8
import com.example.ui.theme.leafButtonShape
import com.example.ui.theme.leafCardBorder
import com.example.ui.theme.leafDialogContainerColor
import com.example.ui.theme.leafDialogShape
import com.example.ui.theme.leafPick
import com.example.ui.theme.leafPrimaryButtonColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BodyMeasurementUtcDatePickerDialog(
    initialDate: LocalDate,
    todayEpochDay: Long,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val initialUtcMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val selectableDates = remember(todayEpochDay) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val pickedDay = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                return pickedDay <= todayEpochDay
            }
        }
    }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialUtcMillis,
        selectableDates = selectableDates
    )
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
                .widthIn(max = 520.dp)
                .testTag("body_meas_date_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing12)
            ) {
                Text(
                    text = stringResource(R.string.date_picker_select_date),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = Spacing12, vertical = Spacing4)
                )
                DatePicker(
                    state = datePickerState,
                    title = null,
                    headline = null,
                    showModeToggle = false
                )
                Spacer(modifier = Modifier.height(Spacing8))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = MinTouchTarget)
                    ) {
                        Text(text = stringResource(R.string.body_meas_action_cancel))
                    }
                    Spacer(modifier = Modifier.width(Spacing8))
                    Button(
                        onClick = {
                            datePickerState.selectedDateMillis?.let { millis ->
                                onConfirm(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                            }
                        },
                        enabled = datePickerState.selectedDateMillis != null,
                        shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                        colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                        modifier = Modifier.heightIn(min = MinTouchTarget)
                    ) {
                        Text(text = stringResource(R.string.export_action_ok))
                    }
                }
            }
        }
    }
}
