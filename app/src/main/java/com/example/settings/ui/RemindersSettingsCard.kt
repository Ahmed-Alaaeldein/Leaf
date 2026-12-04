package com.example.settings.ui

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.reminders.domain.ReminderId
import com.example.reminders.domain.RemindersConfig
import com.example.reminders.domain.SingleReminderConfig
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
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RemindersSettingsCard(
    config: RemindersConfig,
    permissionBannerState: ReminderPermissionBannerState,
    onToggleMaster: (Boolean) -> Unit,
    onToggleReminder: (ReminderId, Boolean) -> Unit,
    onUpdateTime: (ReminderId, LocalTime) -> Unit,
    onUpdateDays: (ReminderId, Set<DayOfWeek>) -> Unit,
    onGrantPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var editingTimeForReminder by remember { mutableStateOf<SingleReminderConfig?>(null) }

    Card(
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = CardElevation),
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_reminders_card")
    ) {
        Column(modifier = Modifier.padding(Spacing16)) {
            Text(
                text = stringResource(R.string.settings_section_reminders),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(Spacing8))

            // Master switch row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing12),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget)
                    .clickable { onToggleMaster(!config.masterEnabled) }
                    .padding(vertical = Spacing4)
                    .testTag("settings_reminders_master_row")
            ) {
                Text(
                    text = stringResource(R.string.settings_reminders_master_title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = config.masterEnabled,
                    onCheckedChange = onToggleMaster,
                    colors = appSwitchColors(),
                    thumbContent = appSwitchThumbContent(config.masterEnabled),
                    modifier = Modifier.testTag("settings_reminders_master_switch")
                )
            }

            Spacer(modifier = Modifier.height(Spacing4))

            Text(
                text = stringResource(R.string.settings_reminders_master_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("settings_reminders_master_desc")
            )

            // Permission banner (if reminders enabled but permission missing)
            if (config.masterEnabled) {
                when (permissionBannerState) {
                    ReminderPermissionBannerState.NEEDS_GRANT -> {
                        Spacer(modifier = Modifier.height(Spacing12))
                        Text(
                            text = stringResource(R.string.settings_reminders_perm_banner_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("settings_reminders_perm_banner_desc")
                        )
                        Spacer(modifier = Modifier.height(Spacing8))
                        Button(
                            onClick = onGrantPermission,
                            shape = CardShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MinTouchTarget)
                                .testTag("settings_reminders_perm_grant_button")
                        ) {
                            Text(text = stringResource(R.string.settings_reminders_perm_grant_button))
                        }
                    }
                    ReminderPermissionBannerState.DENIED_OPEN_SETTINGS -> {
                        Spacer(modifier = Modifier.height(Spacing12))
                        Text(
                            text = stringResource(R.string.settings_reminders_perm_denied_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("settings_reminders_perm_denied_desc")
                        )
                        Spacer(modifier = Modifier.height(Spacing8))
                        OutlinedButton(
                            onClick = onOpenNotificationSettings,
                            shape = CardShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MinTouchTarget)
                                .testTag("settings_reminders_perm_open_settings_button")
                        ) {
                            Text(text = stringResource(R.string.settings_reminders_perm_open_settings_button))
                        }
                    }
                    ReminderPermissionBannerState.NONE -> Unit
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = Spacing12)
                )

                // 6 Reminder rows
                ReminderRow(
                    config = config.breakfast,
                    title = stringResource(R.string.settings_reminders_meal_breakfast),
                    context = context,
                    onToggle = { onToggleReminder(ReminderId.MEAL_BREAKFAST, it) },
                    onEditTimeClick = { editingTimeForReminder = config.breakfast }
                )

                ReminderRow(
                    config = config.lunch,
                    title = stringResource(R.string.settings_reminders_meal_lunch),
                    context = context,
                    onToggle = { onToggleReminder(ReminderId.MEAL_LUNCH, it) },
                    onEditTimeClick = { editingTimeForReminder = config.lunch }
                )

                ReminderRow(
                    config = config.dinner,
                    title = stringResource(R.string.settings_reminders_meal_dinner),
                    context = context,
                    onToggle = { onToggleReminder(ReminderId.MEAL_DINNER, it) },
                    onEditTimeClick = { editingTimeForReminder = config.dinner }
                )

                ReminderRow(
                    config = config.snack,
                    title = stringResource(R.string.settings_reminders_meal_snack),
                    context = context,
                    onToggle = { onToggleReminder(ReminderId.MEAL_SNACK, it) },
                    onEditTimeClick = { editingTimeForReminder = config.snack }
                )

                // Weigh-in reminder (single-select weekday)
                ReminderRow(
                    config = config.weighIn,
                    title = stringResource(R.string.settings_reminders_weigh_in),
                    context = context,
                    onToggle = { onToggleReminder(ReminderId.WEIGH_IN, it) },
                    onEditTimeClick = { editingTimeForReminder = config.weighIn }
                )
                if (config.weighIn.enabled) {
                    WeekdaySelector(
                        selectedDays = config.weighIn.days,
                        multiSelect = false,
                        reminderTag = "weigh_in",
                        onDayToggled = { day ->
                            onUpdateDays(ReminderId.WEIGH_IN, setOf(day))
                        }
                    )
                }

                // Workout reminder (multi-select weekdays)
                ReminderRow(
                    config = config.workout,
                    title = stringResource(R.string.settings_reminders_workout),
                    context = context,
                    onToggle = { onToggleReminder(ReminderId.WORKOUT, it) },
                    onEditTimeClick = { editingTimeForReminder = config.workout }
                )
                if (config.workout.enabled) {
                    WeekdaySelector(
                        selectedDays = config.workout.days,
                        multiSelect = true,
                        reminderTag = "workout",
                        onDayToggled = { day ->
                            val currentDays = config.workout.days
                            val newDays = if (currentDays.contains(day)) {
                                currentDays - day
                            } else {
                                currentDays + day
                            }
                            onUpdateDays(ReminderId.WORKOUT, newDays)
                        }
                    )
                    if (config.workout.days.isEmpty()) {
                        Text(
                            text = stringResource(R.string.settings_reminders_no_days_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .padding(horizontal = Spacing8, vertical = Spacing4)
                                .testTag("settings_reminders_workout_no_days_warning")
                        )
                    }
                }
            }
        }
    }

    // Material 3 TimePicker Dialog
    val editing = editingTimeForReminder
    if (editing != null) {
        val is24Hour = DateFormat.is24HourFormat(context)
        val timePickerState = rememberTimePickerState(
            initialHour = editing.time.hour,
            initialMinute = editing.time.minute,
            is24Hour = is24Hour
        )

        AlertDialog(
            onDismissRequest = { editingTimeForReminder = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val newTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                        onUpdateTime(editing.id, newTime)
                        editingTimeForReminder = null
                    },
                    modifier = Modifier.testTag("time_picker_confirm_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { editingTimeForReminder = null },
                    modifier = Modifier.testTag("time_picker_cancel_button")
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            title = {
                Text(
                    text = stringResource(R.string.settings_reminders_time_dialog_title),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TimePicker(
                        state = timePickerState,
                        modifier = Modifier.testTag("time_picker_dialog")
                    )
                }
            }
        )
    }
}

@Composable
private fun ReminderRow(
    config: SingleReminderConfig,
    title: String,
    context: Context,
    onToggle: (Boolean) -> Unit,
    onEditTimeClick: () -> Unit
) {
    val tag = config.id.name.lowercase(Locale.ROOT)
    val formattedTime = formatLocalTime(context, config.time)
    val statusText = if (config.enabled) {
        stringResource(R.string.settings_reminders_a11y_on)
    } else {
        stringResource(R.string.settings_reminders_a11y_off)
    }
    val a11yDesc = stringResource(R.string.settings_reminders_a11y_row, title, formattedTime, statusText)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .padding(vertical = Spacing4)
            .semantics(mergeDescendants = false) {
                contentDescription = a11yDesc
            }
            .testTag("settings_reminders_row_$tag")
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable { onToggle(!config.enabled) }
                .padding(vertical = Spacing4)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        OutlinedButton(
            onClick = onEditTimeClick,
            shape = CardShape,
            modifier = Modifier
                .heightIn(min = MinTouchTarget)
                .testTag("settings_reminders_time_$tag")
        ) {
            Text(
                text = formattedTime,
                style = MaterialTheme.typography.labelLarge
            )
        }

        Spacer(modifier = Modifier.width(Spacing8))

        Switch(
            checked = config.enabled,
            onCheckedChange = onToggle,
            colors = appSwitchColors(),
            thumbContent = appSwitchThumbContent(config.enabled),
            modifier = Modifier.testTag("settings_reminders_switch_$tag")
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekdaySelector(
    selectedDays: Set<DayOfWeek>,
    multiSelect: Boolean,
    reminderTag: String,
    onDayToggled: (DayOfWeek) -> Unit
) {
    val days = listOf(
        DayOfWeek.MONDAY to R.string.settings_reminders_day_mon to R.string.settings_reminders_day_mon_full,
        DayOfWeek.TUESDAY to R.string.settings_reminders_day_tue to R.string.settings_reminders_day_tue_full,
        DayOfWeek.WEDNESDAY to R.string.settings_reminders_day_wed to R.string.settings_reminders_day_wed_full,
        DayOfWeek.THURSDAY to R.string.settings_reminders_day_thu to R.string.settings_reminders_day_thu_full,
        DayOfWeek.FRIDAY to R.string.settings_reminders_day_fri to R.string.settings_reminders_day_fri_full,
        DayOfWeek.SATURDAY to R.string.settings_reminders_day_sat to R.string.settings_reminders_day_sat_full,
        DayOfWeek.SUNDAY to R.string.settings_reminders_day_sun to R.string.settings_reminders_day_sun_full
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing4),
        verticalArrangement = Arrangement.spacedBy(Spacing4),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing4)
            .then(if (!multiSelect) Modifier.selectableGroup() else Modifier)
            .testTag("settings_reminders_chips_$reminderTag")
    ) {
        for ((dayPair, fullRes) in days) {
            val (day, shortRes) = dayPair
            val isSelected = selectedDays.contains(day)
            val fullLabel = stringResource(fullRes)

            FilterChip(
                selected = isSelected,
                onClick = { onDayToggled(day) },
                label = {
                    Text(
                        text = stringResource(shortRes),
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                shape = CardShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier
                    .heightIn(min = MinTouchTarget)
                    .semantics {
                        contentDescription = fullLabel
                    }
                    .testTag("settings_reminders_chip_${reminderTag}_${day.value}")
            )
        }
    }
}

fun formatLocalTime(context: Context, time: LocalTime): String {
    val is24Hour = DateFormat.is24HourFormat(context)
    val pattern = if (is24Hour) "HH:mm" else "h:mm a"
    return time.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
}
