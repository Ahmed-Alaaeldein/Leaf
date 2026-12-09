package com.example.progress.ui

import com.example.util.PinnedLocaleFormatters
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.example.R
import com.example.activityextras.domain.ActivityMetricSlotState
import com.example.activityextras.domain.DistancePresentation
import com.example.activityextras.domain.ExerciseListPresentation
import com.example.activityextras.domain.ExerciseTypeCategory
import com.example.activityextras.domain.MAX_EXERCISE_SESSIONS_PER_DAY
import com.example.activityextras.domain.ProgressActivityExtrasUiState
import com.example.activityextras.domain.TotalCaloriesPresentation
import com.example.activityextras.domain.formatActivitySessionTime
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.settings.data.DistanceUnit
import com.example.ui.theme.CardBorderWidth
import com.example.ui.theme.CardElevation
import com.example.ui.theme.CardShape
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.Spacing12
import com.example.ui.theme.Spacing4
import com.example.ui.theme.Spacing8
import com.example.vitals.domain.DurationParts
import com.example.weight.ui.formatRelativeWeightDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ProgressActivityCard(
    activityState: ProgressActivityExtrasUiState,
    showDayNavigation: Boolean,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    is24HourOverride: Boolean? = null,
    modifier: Modifier = Modifier
) {
    if (activityState is ProgressActivityExtrasUiState.Hidden) return

    Card(
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = CardElevation),
        modifier = modifier
            .fillMaxWidth()
            .testTag("progress_activity_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing12),
            verticalArrangement = Arrangement.spacedBy(Spacing8)
        ) {
            Text(
                text = stringResource(R.string.activity_progress_card_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("progress_activity_card_title")
            )

            when (activityState) {
                ProgressActivityExtrasUiState.Hidden -> Unit

                is ProgressActivityExtrasUiState.Unavailable -> {
                    val message = if (activityState.reason == HealthConnectAvailability.UPDATE_REQUIRED) {
                        stringResource(R.string.vitals_progress_update_required)
                    } else {
                        stringResource(R.string.vitals_progress_unavailable)
                    }
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("progress_activity_unavailable_text")
                    )
                    if (activityState.reason == HealthConnectAvailability.UPDATE_REQUIRED) {
                        OutlinedButton(
                            onClick = onOpenSettings,
                            shape = CardShape,
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("progress_activity_open_settings_button")
                        ) {
                            Text(text = stringResource(R.string.action_open_settings))
                        }
                    }
                }

                is ProgressActivityExtrasUiState.Loading -> {
                    if (showDayNavigation) {
                        ActivityDayNavigationRow(
                            selectedEpochDay = activityState.selectedEpochDay,
                            todayEpochDay = activityState.todayEpochDay,
                            canGoPrevious = activityState.canGoPrevious,
                            canGoNext = activityState.canGoNext,
                            onPreviousDay = onPreviousDay,
                            onNextDay = onNextDay
                        )
                    }
                    Text(
                        text = stringResource(R.string.activity_progress_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("progress_activity_loading_text")
                    )
                }

                is ProgressActivityExtrasUiState.Error -> {
                    if (showDayNavigation) {
                        ActivityDayNavigationRow(
                            selectedEpochDay = activityState.selectedEpochDay,
                            todayEpochDay = activityState.todayEpochDay,
                            canGoPrevious = activityState.canGoPrevious,
                            canGoNext = activityState.canGoNext,
                            onPreviousDay = onPreviousDay,
                            onNextDay = onNextDay
                        )
                    }
                    Text(
                        text = stringResource(R.string.activity_progress_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("progress_activity_error_text")
                    )
                    OutlinedButton(
                        onClick = onRetry,
                        shape = CardShape,
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .testTag("progress_activity_retry_button")
                    ) {
                        Text(text = stringResource(R.string.action_retry))
                    }
                }

                is ProgressActivityExtrasUiState.Content -> {
                    if (showDayNavigation) {
                        ActivityDayNavigationRow(
                            selectedEpochDay = activityState.selectedEpochDay,
                            todayEpochDay = activityState.todayEpochDay,
                            canGoPrevious = activityState.canGoPrevious,
                            canGoNext = activityState.canGoNext,
                            onPreviousDay = onPreviousDay,
                            onNextDay = onNextDay
                        )
                    }

                    ActivityMetricsBody(
                        state = activityState,
                        is24HourOverride = is24HourOverride,
                        onRetry = onRetry,
                        onOpenSettings = onOpenSettings
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityDayNavigationRow(
    selectedEpochDay: Long,
    todayEpochDay: Long,
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit
) {
    val dateFormatter = remember {
        PinnedLocaleFormatters.dateOfPattern("EEE, MMM d")
    }
    val dateLabel = formatRelativeWeightDate(
        epochDay = selectedEpochDay,
        todayEpochDay = todayEpochDay,
        dateFormatter = dateFormatter
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        IconButton(
            onClick = onPreviousDay,
            enabled = canGoPrevious,
            modifier = Modifier
                .defaultMinSize(minWidth = MinTouchTarget, minHeight = MinTouchTarget)
                .testTag("progress_activity_prev_day_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.vitals_progress_prev_day_desc)
            )
        }
        Text(
            text = dateLabel,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .testTag("progress_activity_date_label")
        )
        IconButton(
            onClick = onNextDay,
            enabled = canGoNext,
            modifier = Modifier
                .defaultMinSize(minWidth = MinTouchTarget, minHeight = MinTouchTarget)
                .testTag("progress_activity_next_day_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.vitals_progress_next_day_desc)
            )
        }
    }
}

@Composable
private fun ActivityMetricsBody(
    state: ProgressActivityExtrasUiState.Content,
    is24HourOverride: Boolean?,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var hasRenderedSection = false

    @Composable
    fun separatorIfNeeded() {
        if (hasRenderedSection) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        hasRenderedSection = true
    }

    state.distance?.let { slot ->
        separatorIfNeeded()
        DistanceSection(
            slot = slot,
            onOpenSettings = onOpenSettings,
            onRetry = onRetry
        )
    }

    state.totalCalories?.let { slot ->
        separatorIfNeeded()
        TotalCaloriesSection(
            slot = slot,
            onOpenSettings = onOpenSettings,
            onRetry = onRetry
        )
    }

    state.exercise?.let { slot ->
        separatorIfNeeded()
        ExerciseSessionsSection(
            slot = slot,
            is24HourOverride = is24HourOverride,
            onOpenSettings = onOpenSettings,
            onRetry = onRetry
        )
    }
}

@Composable
private fun DistanceSection(
    slot: ActivityMetricSlotState<DistancePresentation>,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing4),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("progress_activity_distance_section")
    ) {
        Text(
            text = stringResource(R.string.activity_metric_distance),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        when (slot) {
            ActivityMetricSlotState.PermissionNeeded ->
                MetricPermissionNeededRow(
                    tagPrefix = "progress_activity_distance",
                    onOpenSettings = onOpenSettings
                )
            ActivityMetricSlotState.ReadError ->
                MetricReadErrorRow(
                    tagPrefix = "progress_activity_distance",
                    onRetry = onRetry
                )
            ActivityMetricSlotState.NoData -> {
                Text(
                    text = stringResource(R.string.activity_no_data_from_tracker),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("progress_activity_distance_no_data")
                )
            }
            is ActivityMetricSlotState.Available -> {
                val resId = if (slot.data.unit == DistanceUnit.KILOMETERS) {
                    R.string.activity_distance_km_value
                } else {
                    R.string.activity_distance_mi_value
                }
                Text(
                    text = stringResource(resId, slot.data.formattedValue),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("progress_activity_distance_value")
                )
            }
        }
    }
}

@Composable
private fun TotalCaloriesSection(
    slot: ActivityMetricSlotState<TotalCaloriesPresentation>,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing4),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("progress_activity_total_cal_section")
    ) {
        Text(
            text = stringResource(R.string.activity_metric_total_calories),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        when (slot) {
            ActivityMetricSlotState.PermissionNeeded ->
                MetricPermissionNeededRow(
                    tagPrefix = "progress_activity_total_cal",
                    onOpenSettings = onOpenSettings
                )
            ActivityMetricSlotState.ReadError ->
                MetricReadErrorRow(
                    tagPrefix = "progress_activity_total_cal",
                    onRetry = onRetry
                )
            ActivityMetricSlotState.NoData -> {
                Text(
                    text = stringResource(R.string.activity_no_data_from_tracker),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("progress_activity_total_cal_no_data")
                )
            }
            is ActivityMetricSlotState.Available -> {
                Text(
                    text = stringResource(R.string.activity_total_calories_value, slot.data.formattedKcal),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("progress_activity_total_cal_value")
                )
            }
        }
        Text(
            text = stringResource(R.string.activity_total_calories_subtext),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("progress_activity_total_cal_subtext")
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseSessionsSection(
    slot: ActivityMetricSlotState<ExerciseListPresentation>,
    is24HourOverride: Boolean?,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing8),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("progress_activity_sessions_section")
    ) {
        Text(
            text = stringResource(R.string.activity_metric_sessions),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        when (slot) {
            ActivityMetricSlotState.PermissionNeeded ->
                MetricPermissionNeededRow(
                    tagPrefix = "progress_activity_sessions",
                    onOpenSettings = onOpenSettings
                )
            ActivityMetricSlotState.ReadError ->
                MetricReadErrorRow(
                    tagPrefix = "progress_activity_sessions",
                    onRetry = onRetry
                )
            ActivityMetricSlotState.NoData -> {
                Text(
                    text = stringResource(R.string.activity_no_data_from_tracker),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("progress_activity_sessions_no_data")
                )
            }
            is ActivityMetricSlotState.Available -> {
                val list = slot.data
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing8),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    list.sessions.forEachIndexed { index, session ->
                        val fallbackTitle = stringResource(R.string.activity_exercise_type_workout)
                        val mappedTypeLabel = exerciseCategoryLabel(session.category)
                        val primaryLabel = mappedTypeLabel ?: session.title ?: fallbackTitle
                        val secondaryTitle = session.title?.takeIf { title ->
                            mappedTypeLabel != null && !title.equals(primaryLabel, ignoreCase = true)
                        }
                        val timeText = if (is24HourOverride != null) {
                            formatActivitySessionTime(
                                instant = session.startTime,
                                is24Hour = is24HourOverride
                            )
                        } else {
                            session.startTimeFormatted
                        }
                        val durationText = formatActivityDuration(session.duration)
                        val metaText = stringResource(
                            R.string.activity_session_row_meta,
                            timeText,
                            durationText
                        )
                        val a11yText = buildList {
                            add(primaryLabel)
                            if (secondaryTitle != null) add(secondaryTitle)
                            add(metaText)
                        }.joinToString(", ")

                        Column(
                            verticalArrangement = Arrangement.spacedBy(Spacing4),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) { contentDescription = a11yText }
                                .testTag("progress_activity_session_item_$index")
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(Spacing8),
                                verticalArrangement = Arrangement.spacedBy(Spacing4),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = primaryLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = metaText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                            if (secondaryTitle != null) {
                                Text(
                                    text = secondaryTitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (list.truncated) {
                        Text(
                            text = stringResource(
                                R.string.activity_sessions_more_truncated,
                                MAX_EXERCISE_SESSIONS_PER_DAY
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("progress_activity_sessions_truncated")
                        )
                    }

                    if (list.sourceLabel.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.activity_sessions_source_line, list.sourceLabel),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("progress_activity_sessions_source")
                        )
                    }

                    if (list.otherSourcesHidden) {
                        Text(
                            text = stringResource(R.string.activity_sessions_other_sources_hidden),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("progress_activity_other_sources_hidden")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricPermissionNeededRow(
    tagPrefix: String,
    onOpenSettings: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing4)) {
        Text(
            text = stringResource(R.string.activity_metric_permission_needed),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("${tagPrefix}_perm_needed")
        )
        TextButton(
            onClick = onOpenSettings,
            contentPadding = PaddingValues(horizontal = Spacing8, vertical = Spacing4),
            modifier = Modifier
                .heightIn(min = MinTouchTarget)
                .testTag("${tagPrefix}_open_settings_button")
        ) {
            Text(text = stringResource(R.string.action_open_settings))
        }
    }
}

@Composable
private fun MetricReadErrorRow(
    tagPrefix: String,
    onRetry: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing4)) {
        Text(
            text = stringResource(R.string.activity_metric_read_error),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("${tagPrefix}_read_error")
        )
        TextButton(
            onClick = onRetry,
            contentPadding = PaddingValues(horizontal = Spacing8, vertical = Spacing4),
            modifier = Modifier
                .heightIn(min = MinTouchTarget)
                .testTag("${tagPrefix}_retry_button")
        ) {
            Text(text = stringResource(R.string.action_retry))
        }
    }
}

@Composable
private fun formatActivityDuration(parts: DurationParts): String {
    return if (parts.hours > 0L) {
        stringResource(R.string.vitals_duration_hours_minutes, parts.hours, parts.minutes)
    } else {
        stringResource(R.string.vitals_duration_minutes, parts.minutes)
    }
}

@Composable
private fun exerciseCategoryLabel(category: ExerciseTypeCategory): String? {
    val resId = when (category) {
        ExerciseTypeCategory.WALKING -> R.string.activity_exercise_type_walking
        ExerciseTypeCategory.RUNNING -> R.string.activity_exercise_type_running
        ExerciseTypeCategory.BIKING -> R.string.activity_exercise_type_biking
        ExerciseTypeCategory.STRENGTH_TRAINING -> R.string.activity_exercise_type_strength
        ExerciseTypeCategory.HIIT -> R.string.activity_exercise_type_hiit
        ExerciseTypeCategory.SWIMMING -> R.string.activity_exercise_type_swimming
        ExerciseTypeCategory.YOGA -> R.string.activity_exercise_type_yoga
        ExerciseTypeCategory.HIKING -> R.string.activity_exercise_type_hiking
        ExerciseTypeCategory.ROWING -> R.string.activity_exercise_type_rowing
        ExerciseTypeCategory.ELLIPTICAL -> R.string.activity_exercise_type_elliptical
        ExerciseTypeCategory.STAIR_CLIMBING -> R.string.activity_exercise_type_stair_climbing
        ExerciseTypeCategory.DANCING -> R.string.activity_exercise_type_dancing
        ExerciseTypeCategory.PILATES -> R.string.activity_exercise_type_pilates
        ExerciseTypeCategory.STRETCHING -> R.string.activity_exercise_type_stretching
        ExerciseTypeCategory.FOOTBALL_OR_SOCCER -> R.string.activity_exercise_type_soccer
        ExerciseTypeCategory.OTHER -> return null
    }
    return stringResource(resId)
}
