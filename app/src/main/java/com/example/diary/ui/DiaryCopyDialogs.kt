package com.example.diary.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.diary.data.MealType
import com.example.ui.theme.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun diaryLocalDateToUtcMillis(date: LocalDate): Long {
    return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

internal fun diaryUtcMillisToLocalDate(millis: Long): LocalDate {
    return Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CopyMealDialog(
    sourceMeal: MealType,
    sourceDate: LocalDate,
    entryCount: Int,
    today: LocalDate = LocalDate.now(),
    onDismiss: () -> Unit,
    onConfirm: (destMeal: MealType, destDate: LocalDate) -> Unit
) {
    var selectedMeal by rememberSaveable { mutableStateOf(sourceMeal) }
    var selectedEpochDay by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    val destDate = LocalDate.ofEpochDay(selectedEpochDay)
    val isDuplicate = selectedMeal == sourceMeal && destDate == sourceDate
    val cancelFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { cancelFocusRequester.requestFocus() }
    }

    if (showDatePicker) {
        DiaryUtcDatePickerDialog(
            title = stringResource(R.string.date_picker_select_date),
            initialDate = destDate,
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                selectedEpochDay = picked.toEpochDay()
                showDatePicker = false
            }
        )
    }

    val fullDateFormatter = remember {
        DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())
    }
    val shortDateFormatter = remember {
        DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    }
    val sourceMealLabel = stringResource(sourceMeal.labelRes)
    val destMealLabel = stringResource(selectedMeal.labelRes)
    val formattedDestDateShort = destDate.format(shortDateFormatter)
    val formattedDestDateFull = destDate.format(fullDateFormatter)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = leafPick(CardShape) { leafDialogShape() },
            color = leafPick(MaterialTheme.colorScheme.surface) { leafDialogContainerColor() },
            tonalElevation = leafPick(Spacing6) { Spacing0 },
            border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
            modifier = Modifier
                .padding(Spacing16)
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("copy_meal_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing16)
            ) {
                Text(
                    text = stringResource(R.string.copy_meal_dialog_title, sourceMealLabel),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(Spacing12))

                Text(
                    text = stringResource(R.string.copy_destination_meal_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(Spacing4))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing8),
                    verticalArrangement = Arrangement.spacedBy(Spacing4),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MealType.entries.forEach { meal ->
                        val isSelected = selectedMeal == meal
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedMeal = meal },
                            label = { Text(text = stringResource(meal.labelRes)) },
                            shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                            colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                            border = leafPick(FilterChipDefaults.filterChipBorder(enabled = true, selected = isSelected)) { leafFilterChipBorder(isSelected) },
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("copy_meal_dest_${meal.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(Spacing12))

                Text(
                    text = stringResource(R.string.copy_destination_date_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(Spacing4))

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = leafPick(CardShape) { leafButtonShape() },
                    colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                    border = leafPick(ButtonDefaults.outlinedButtonBorder(enabled = true)) { leafOutlinedButtonBorder() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MinTouchTarget)
                        .testTag("copy_meal_date_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing8),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = null
                        )
                        Text(text = formattedDestDateFull)
                    }
                }

                Spacer(modifier = Modifier.height(Spacing12))

                if (isDuplicate) {
                    Surface(
                        shape = leafPick(CardShape) { leafCardShape() },
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("copy_duplicate_warning_banner")
                    ) {
                        val warningText = if (entryCount == 1) {
                            stringResource(
                                R.string.copy_meal_duplicate_warning_single,
                                destMealLabel,
                                formattedDestDateShort
                            )
                        } else {
                            stringResource(
                                R.string.copy_meal_duplicate_warning,
                                entryCount,
                                destMealLabel,
                                formattedDestDateShort
                            )
                        }
                        Text(
                            text = warningText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(Spacing12)
                        )
                    }
                } else {
                    val summaryText = if (entryCount == 1) {
                        stringResource(
                            R.string.copy_meal_confirm_summary_single,
                            destMealLabel,
                            formattedDestDateShort
                        )
                    } else {
                        stringResource(
                            R.string.copy_meal_confirm_summary,
                            entryCount,
                            destMealLabel,
                            formattedDestDateShort
                        )
                    }
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("copy_meal_summary_text")
                    )
                }

                Spacer(modifier = Modifier.height(Spacing16))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .focusRequester(cancelFocusRequester)
                            .testTag("copy_meal_cancel_button")
                    ) {
                        Text(text = stringResource(R.string.action_cancel))
                    }
                    Spacer(modifier = Modifier.width(Spacing8))
                    Button(
                        onClick = { onConfirm(selectedMeal, destDate) },
                        shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                        colors = if (isDuplicate) {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        } else {
                            leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() }
                        },
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .testTag("copy_meal_confirm_button")
                    ) {
                        Text(
                            text = stringResource(
                                if (isDuplicate) R.string.action_duplicate else R.string.action_copy
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CopyDayDialog(
    sourceDate: LocalDate,
    entryCount: Int,
    today: LocalDate = LocalDate.now(),
    onDismiss: () -> Unit,
    onConfirm: (destDate: LocalDate) -> Unit
) {
    var selectedEpochDay by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    val destDate = LocalDate.ofEpochDay(selectedEpochDay)
    val isDuplicate = destDate == sourceDate
    val cancelFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { cancelFocusRequester.requestFocus() }
    }

    if (showDatePicker) {
        DiaryUtcDatePickerDialog(
            title = stringResource(R.string.date_picker_select_date),
            initialDate = destDate,
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                selectedEpochDay = picked.toEpochDay()
                showDatePicker = false
            }
        )
    }

    val fullDateFormatter = remember {
        DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())
    }
    val shortDateFormatter = remember {
        DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    }
    val formattedDestDateShort = destDate.format(shortDateFormatter)
    val formattedDestDateFull = destDate.format(fullDateFormatter)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = leafPick(CardShape) { leafDialogShape() },
            color = leafPick(MaterialTheme.colorScheme.surface) { leafDialogContainerColor() },
            tonalElevation = leafPick(Spacing6) { Spacing0 },
            border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
            modifier = Modifier
                .padding(Spacing16)
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("copy_day_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing16)
            ) {
                Text(
                    text = stringResource(R.string.copy_day_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(Spacing12))

                Text(
                    text = stringResource(R.string.copy_destination_date_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(Spacing4))

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = leafPick(CardShape) { leafButtonShape() },
                    colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                    border = leafPick(ButtonDefaults.outlinedButtonBorder(enabled = true)) { leafOutlinedButtonBorder() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MinTouchTarget)
                        .testTag("copy_day_date_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing8),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = null
                        )
                        Text(text = formattedDestDateFull)
                    }
                }

                Spacer(modifier = Modifier.height(Spacing12))

                if (isDuplicate) {
                    Surface(
                        shape = leafPick(CardShape) { leafCardShape() },
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("copy_day_duplicate_warning_banner")
                    ) {
                        val warningText = if (entryCount == 1) {
                            stringResource(R.string.copy_day_duplicate_warning_single, formattedDestDateShort)
                        } else {
                            stringResource(R.string.copy_day_duplicate_warning, entryCount, formattedDestDateShort)
                        }
                        Text(
                            text = warningText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(Spacing12)
                        )
                    }
                } else {
                    val summaryText = if (entryCount == 1) {
                        stringResource(R.string.copy_day_confirm_summary_single, formattedDestDateShort)
                    } else {
                        stringResource(R.string.copy_day_confirm_summary, entryCount, formattedDestDateShort)
                    }
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("copy_day_summary_text")
                    )
                }

                Spacer(modifier = Modifier.height(Spacing16))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .focusRequester(cancelFocusRequester)
                            .testTag("copy_day_cancel_button")
                    ) {
                        Text(text = stringResource(R.string.action_cancel))
                    }
                    Spacer(modifier = Modifier.width(Spacing8))
                    Button(
                        onClick = { onConfirm(destDate) },
                        shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                        colors = if (isDuplicate) {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        } else {
                            leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() }
                        },
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .testTag("copy_day_confirm_button")
                    ) {
                        Text(
                            text = stringResource(
                                if (isDuplicate) R.string.action_duplicate else R.string.action_copy
                            )
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiaryUtcDatePickerDialog(
    title: String,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = diaryLocalDateToUtcMillis(initialDate)
    )
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = leafPick(CardShape) { leafDialogShape() },
            color = leafPick(MaterialTheme.colorScheme.surface) { leafDialogContainerColor() },
            tonalElevation = leafPick(Spacing6) { Spacing0 },
            border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
            modifier = Modifier
                .padding(Spacing16)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("diary_date_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing12)
            ) {
                Text(
                    text = title,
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
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .testTag("diary_date_picker_cancel")
                    ) {
                        Text(text = stringResource(R.string.action_cancel))
                    }
                    Spacer(modifier = Modifier.width(Spacing8))
                    Button(
                        onClick = {
                            datePickerState.selectedDateMillis?.let { millis ->
                                onConfirm(diaryUtcMillisToLocalDate(millis))
                            }
                        },
                        enabled = datePickerState.selectedDateMillis != null,
                        shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                        colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .testTag("diary_date_picker_confirm")
                    ) {
                        Text(text = stringResource(R.string.export_action_ok))
                    }
                }
            }
        }
    }
}
