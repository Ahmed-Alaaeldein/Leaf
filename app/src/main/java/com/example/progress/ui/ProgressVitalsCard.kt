package com.example.progress.ui

import com.example.util.PinnedLocaleFormatters
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.settings.data.VitalsGlucoseUnit
import com.example.settings.data.VitalsTempUnit
import com.example.ui.theme.*
import com.example.vitals.domain.DurationParts
import com.example.vitals.domain.ProgressVitalsUiState
import com.example.vitals.domain.SleepBarSegment
import com.example.vitals.domain.SleepBarStage
import com.example.vitals.domain.SleepPresentation
import com.example.vitals.domain.VitalsMetricType
import com.example.vitals.domain.distributeSleepSegmentWidths
import com.example.weight.ui.formatRelativeWeightDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ProgressVitalsCard(
    vitalsState: ProgressVitalsUiState,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (vitalsState is ProgressVitalsUiState.Hidden) return

    Card(
        shape = leafPick(CardShape) { leafCardShape() },
        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
        border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outlineVariant)) { leafCardBorder() },
        elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(LocalLeafTokens.current.cardElevation) },
        modifier = modifier
            .fillMaxWidth()
            .testTag("progress_vitals_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing12),
            verticalArrangement = Arrangement.spacedBy(Spacing8)
        ) {
            Text(
                text = stringResource(R.string.vitals_section_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("progress_vitals_card_title")
            )

            when (vitalsState) {
                ProgressVitalsUiState.Hidden -> Unit

                is ProgressVitalsUiState.NeedsPermission -> {
                    Text(
                        text = stringResource(R.string.vitals_progress_no_permission),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("progress_vitals_no_permission_text")
                    )
                    OutlinedButton(
                        onClick = onOpenSettings,
                        shape = leafPick(CardShape) { leafButtonShape() },
                        colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                        border = leafPick(ButtonDefaults.outlinedButtonBorder(enabled = true)) { leafOutlinedButtonBorder() },
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .testTag("progress_vitals_open_settings_button")
                    ) {
                        Text(text = stringResource(R.string.action_open_settings))
                    }
                }

                is ProgressVitalsUiState.Unavailable -> {
                    val message = if (vitalsState.reason == HealthConnectAvailability.UPDATE_REQUIRED) {
                        stringResource(R.string.vitals_progress_update_required)
                    } else {
                        stringResource(R.string.vitals_progress_unavailable)
                    }
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("progress_vitals_unavailable_text")
                    )
                    if (vitalsState.reason == HealthConnectAvailability.UPDATE_REQUIRED) {
                        OutlinedButton(
                            onClick = onOpenSettings,
                            shape = leafPick(CardShape) { leafButtonShape() },
                            colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                            border = leafPick(ButtonDefaults.outlinedButtonBorder(enabled = true)) { leafOutlinedButtonBorder() },
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("progress_vitals_open_settings_button")
                        ) {
                            Text(text = stringResource(R.string.action_open_settings))
                        }
                    }
                }

                is ProgressVitalsUiState.Loading -> {
                    VitalsDayNavigationRow(
                        selectedEpochDay = vitalsState.selectedEpochDay,
                        todayEpochDay = vitalsState.todayEpochDay,
                        canGoPrevious = vitalsState.canGoPrevious,
                        canGoNext = vitalsState.canGoNext,
                        onPreviousDay = onPreviousDay,
                        onNextDay = onNextDay
                    )
                    Text(
                        text = stringResource(R.string.vitals_progress_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("progress_vitals_loading_text")
                    )
                }

                is ProgressVitalsUiState.Error -> {
                    VitalsDayNavigationRow(
                        selectedEpochDay = vitalsState.selectedEpochDay,
                        todayEpochDay = vitalsState.todayEpochDay,
                        canGoPrevious = vitalsState.canGoPrevious,
                        canGoNext = vitalsState.canGoNext,
                        onPreviousDay = onPreviousDay,
                        onNextDay = onNextDay
                    )
                    Text(
                        text = stringResource(R.string.vitals_progress_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("progress_vitals_error_text")
                    )
                    OutlinedButton(
                        onClick = onRetry,
                        shape = leafPick(CardShape) { leafButtonShape() },
                        colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                        border = leafPick(ButtonDefaults.outlinedButtonBorder(enabled = true)) { leafOutlinedButtonBorder() },
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .testTag("progress_vitals_retry_button")
                    ) {
                        Text(text = stringResource(R.string.action_retry))
                    }
                }

                is ProgressVitalsUiState.Content -> {
                    VitalsDayNavigationRow(
                        selectedEpochDay = vitalsState.selectedEpochDay,
                        todayEpochDay = vitalsState.todayEpochDay,
                        canGoPrevious = vitalsState.canGoPrevious,
                        canGoNext = vitalsState.canGoNext,
                        onPreviousDay = onPreviousDay,
                        onNextDay = onNextDay
                    )

                    if (!vitalsState.hasAnyMetricData) {
                        Text(
                            text = stringResource(R.string.vitals_progress_no_data),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("progress_vitals_no_data_text")
                        )
                    } else {
                        VitalsMetricsBody(state = vitalsState)
                    }

                    if (vitalsState.missingMetrics.isNotEmpty()) {
                        val metricLabels = vitalsState.missingMetrics.map { metricDisplayName(it) }
                        Text(
                            text = stringResource(
                                R.string.vitals_progress_not_shared,
                                metricLabels.joinToString(", ")
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("progress_vitals_not_shared_text")
                        )
                        TextButton(
                            onClick = onOpenSettings,
                            contentPadding = PaddingValues(horizontal = Spacing8, vertical = Spacing4),
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("progress_vitals_open_settings_button")
                        ) {
                            Text(text = stringResource(R.string.action_open_settings))
                        }
                    }

                    if (vitalsState.hasFailedMetrics) {
                        Text(
                            text = stringResource(R.string.vitals_progress_some_failed),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("progress_vitals_some_failed_text")
                        )
                        TextButton(
                            onClick = onRetry,
                            contentPadding = PaddingValues(horizontal = Spacing8, vertical = Spacing4),
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("progress_vitals_retry_button")
                        ) {
                            Text(text = stringResource(R.string.action_retry))
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = stringResource(R.string.vitals_progress_footnote),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("progress_vitals_footnote")
                    )
                }
            }
        }
    }
}

@Composable
private fun VitalsDayNavigationRow(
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
                .testTag("progress_vitals_prev_day_button")
        ) {
            LeafNavIconBox {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.vitals_progress_prev_day_desc)
                )
            }
        }
        Text(
            text = dateLabel,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .testTag("progress_vitals_date_label")
        )
        IconButton(
            onClick = onNextDay,
            enabled = canGoNext,
            modifier = Modifier
                .defaultMinSize(minWidth = MinTouchTarget, minHeight = MinTouchTarget)
                .testTag("progress_vitals_next_day_button")
        ) {
            LeafNavIconBox {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.vitals_progress_next_day_desc)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VitalsMetricsBody(state: ProgressVitalsUiState.Content) {
    var hasRenderedMetric = false

    @Composable
    fun separatorIfNeeded() {
        if (hasRenderedMetric) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        hasRenderedMetric = true
    }

    state.sleep?.let { sleep ->
        separatorIfNeeded()
        SleepMetricSection(sleep = sleep)
    }

    state.heartRate?.let { hr ->
        separatorIfNeeded()
        val sourceLine = formatSourceLine(hr.sourceLabel, hr.multipleSources)
        val a11yText = stringResource(
            R.string.vitals_hr_a11y,
            hr.latestBpm,
            hr.latestTimeFormatted,
            hr.minBpm,
            hr.maxBpm,
            hr.avgBpm,
            sourceLine
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing4),
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { contentDescription = a11yText }
                .testTag("progress_vitals_hr_section")
        ) {
            Text(
                text = stringResource(R.string.vitals_metric_heart_rate),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(
                    R.string.vitals_hr_summary,
                    hr.latestBpm,
                    hr.latestTimeFormatted,
                    hr.minBpm,
                    hr.maxBpm,
                    hr.avgBpm
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            SourceCaption(sourceLine = sourceLine)
        }
    }

    state.restingHeartRate?.let { rhr ->
        separatorIfNeeded()
        val sourceLine = formatSourceLine(rhr.sourceLabel, rhr.multipleSources)
        val a11yText = stringResource(R.string.vitals_rhr_a11y, rhr.latestBpm, sourceLine)
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing4),
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { contentDescription = a11yText }
                .testTag("progress_vitals_rhr_section")
        ) {
            Text(
                text = stringResource(R.string.vitals_metric_resting_hr),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.vitals_rhr_value, rhr.latestBpm),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            SourceCaption(sourceLine = sourceLine)
        }
    }

    state.hrv?.let { hrv ->
        separatorIfNeeded()
        val sourceLine = formatSourceLine(hrv.sourceLabel, hrv.multipleSources)
        val a11yText = stringResource(R.string.vitals_hrv_a11y, hrv.latestMsFormatted, sourceLine)
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing4),
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { contentDescription = a11yText }
                .testTag("progress_vitals_hrv_section")
        ) {
            Text(
                text = stringResource(R.string.vitals_metric_hrv),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.vitals_hrv_value, hrv.latestMsFormatted),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            SourceCaption(sourceLine = sourceLine)
        }
    }

    state.oxygenSaturation?.let { spo2 ->
        separatorIfNeeded()
        val sourceLine = formatSourceLine(spo2.sourceLabel, spo2.multipleSources)
        val a11yText = stringResource(
            R.string.vitals_spo2_a11y,
            spo2.latestPctFormatted,
            spo2.minPctFormatted,
            spo2.avgPctFormatted,
            sourceLine
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing4),
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { contentDescription = a11yText }
                .testTag("progress_vitals_spo2_section")
        ) {
            Text(
                text = stringResource(R.string.vitals_metric_spo2),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(
                    R.string.vitals_spo2_summary,
                    spo2.latestPctFormatted,
                    spo2.minPctFormatted,
                    spo2.avgPctFormatted
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            SourceCaption(sourceLine = sourceLine)
        }
    }

    state.respiratoryRate?.let { resp ->
        separatorIfNeeded()
        val sourceLine = formatSourceLine(resp.sourceLabel, resp.multipleSources)
        val a11yText = stringResource(R.string.vitals_resp_a11y, resp.latestRateFormatted, sourceLine)
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing4),
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { contentDescription = a11yText }
                .testTag("progress_vitals_resp_section")
        ) {
            Text(
                text = stringResource(R.string.vitals_metric_resp_rate),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.vitals_resp_value, resp.latestRateFormatted),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            SourceCaption(sourceLine = sourceLine)
        }
    }

    state.bodyTemperature?.let { temp ->
        separatorIfNeeded()
        val lines = temp.readings.map { item ->
            val resId = if (item.unit == VitalsTempUnit.CELSIUS) {
                R.string.vitals_temp_reading_c
            } else {
                R.string.vitals_temp_reading_f
            }
            stringResource(resId, item.valueFormatted, item.timeFormatted)
        }
        RawReadingsSection(
            title = stringResource(R.string.vitals_metric_body_temp),
            lines = lines,
            extraCount = temp.extraNotShownCount,
            sourceLine = formatSourceLine(temp.sourceLabel, temp.multipleSources),
            testTag = "progress_vitals_temp_section"
        )
    }

    state.bloodPressure?.let { bp ->
        separatorIfNeeded()
        val lines = bp.readings.map { item ->
            stringResource(
                R.string.vitals_bp_reading,
                item.systolicMmHg,
                item.diastolicMmHg,
                item.timeFormatted
            )
        }
        RawReadingsSection(
            title = stringResource(R.string.vitals_metric_blood_pressure),
            lines = lines,
            extraCount = bp.extraNotShownCount,
            sourceLine = formatSourceLine(bp.sourceLabel, bp.multipleSources),
            testTag = "progress_vitals_bp_section"
        )
    }

    state.bloodGlucose?.let { glucose ->
        separatorIfNeeded()
        val lines = glucose.readings.map { item ->
            val resId = if (item.unit == VitalsGlucoseUnit.MG_DL) {
                R.string.vitals_glucose_reading_mg
            } else {
                R.string.vitals_glucose_reading_mmol
            }
            stringResource(resId, item.valueFormatted, item.timeFormatted)
        }
        RawReadingsSection(
            title = stringResource(R.string.vitals_metric_blood_glucose),
            lines = lines,
            extraCount = glucose.extraNotShownCount,
            sourceLine = formatSourceLine(glucose.sourceLabel, glucose.multipleSources),
            testTag = "progress_vitals_glucose_section"
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SleepMetricSection(sleep: SleepPresentation) {
    val totalStr = formatDurationText(sleep.totalDuration)
    val bedWakeStr = stringResource(
        R.string.vitals_sleep_bed_wake,
        sleep.bedtimeFormatted,
        sleep.wakeTimeFormatted
    )
    val stageLabels = buildList {
        sleep.deepDuration?.let { add(stringResource(R.string.vitals_sleep_stage_deep, formatDurationText(it))) }
        sleep.lightDuration?.let { add(stringResource(R.string.vitals_sleep_stage_light, formatDurationText(it))) }
        sleep.remDuration?.let { add(stringResource(R.string.vitals_sleep_stage_rem, formatDurationText(it))) }
        sleep.awakeDuration?.let { add(stringResource(R.string.vitals_sleep_stage_awake, formatDurationText(it))) }
    }
    val sourceLine = formatSourceLine(sleep.sourceLabel, sleep.multipleSources)
    val a11yText = buildList {
        add(stringResource(R.string.vitals_metric_sleep))
        add(totalStr)
        add(bedWakeStr)
        addAll(stageLabels)
        if (sourceLine.isNotEmpty()) add(sourceLine)
    }.joinToString(", ")

    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing4),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = a11yText }
            .testTag("progress_vitals_sleep_section")
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing8),
            verticalArrangement = Arrangement.spacedBy(Spacing4),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.vitals_metric_sleep),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = totalStr,
                style = leafPick(MaterialTheme.typography.titleSmall) { LocalLeafTokens.current.monoMd },
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = bedWakeStr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
        }

        if (sleep.barSegments.isNotEmpty()) {
            SleepStageBar(
                segments = sleep.barSegments,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .testTag("progress_vitals_sleep_bar")
            )
        }

        if (stageLabels.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing12),
                verticalArrangement = Arrangement.spacedBy(Spacing4),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("progress_vitals_sleep_stages_text")
            ) {
                stageLabels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        SourceCaption(sourceLine = sourceLine)
    }
}

@Composable
private fun SleepStageBar(
    segments: List<SleepBarSegment>,
    modifier: Modifier = Modifier
) {
    val deepColor = MaterialTheme.colorScheme.primary
    val lightColor = MaterialTheme.colorScheme.secondary
    val remColor = MaterialTheme.colorScheme.tertiary
    val awakeColor = MaterialTheme.colorScheme.surfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline

    Canvas(modifier = modifier) {
        if (segments.isEmpty() || size.width <= 0f || size.height <= 0f) return@Canvas
        val gapPx = 2.dp.toPx()
        val minWidthPx = 4.dp.toPx()
        val strokePx = 1.dp.toPx()
        val radiusPx = 3.dp.toPx()
        val widths = distributeSleepSegmentWidths(
            fractions = segments.map { it.fraction },
            totalWidth = size.width,
            gapWidth = gapPx,
            minSegmentWidth = minWidthPx
        )
        var x = 0f
        segments.forEachIndexed { index, segment ->
            val segWidth = widths.getOrElse(index) { 0f }
            if (segWidth > 0f) {
                val fill = when (segment.stage) {
                    SleepBarStage.DEEP -> deepColor
                    SleepBarStage.LIGHT -> lightColor
                    SleepBarStage.REM -> remColor
                    SleepBarStage.AWAKE -> awakeColor
                }
                val topLeft = Offset(x, strokePx * 0.5f)
                val segSize = Size(
                    width = segWidth,
                    height = (size.height - strokePx).coerceAtLeast(1f)
                )
                val corner = CornerRadius(radiusPx, radiusPx)
                drawRoundRect(
                    color = fill,
                    topLeft = topLeft,
                    size = segSize,
                    cornerRadius = corner
                )
                drawRoundRect(
                    color = outlineColor,
                    topLeft = topLeft,
                    size = segSize,
                    cornerRadius = corner,
                    style = Stroke(width = strokePx)
                )
                x += segWidth + gapPx
            }
        }
    }
}

@Composable
private fun RawReadingsSection(
    title: String,
    lines: List<String>,
    extraCount: Int,
    sourceLine: String,
    testTag: String
) {
    val a11yText = buildList {
        add(title)
        addAll(lines)
        if (extraCount > 0) add(stringResource(R.string.vitals_progress_more_readings, extraCount))
        if (sourceLine.isNotEmpty()) add(sourceLine)
    }.joinToString(", ")

    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing4),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = a11yText }
            .testTag(testTag)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        lines.forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (extraCount > 0) {
            Text(
                text = stringResource(R.string.vitals_progress_more_readings, extraCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SourceCaption(sourceLine = sourceLine)
    }
}

@Composable
private fun SourceCaption(sourceLine: String) {
    if (sourceLine.isEmpty()) return
    Text(
        text = sourceLine,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun formatSourceLine(sourceLabel: String, multipleSources: Boolean): String {
    if (sourceLabel.isEmpty()) return ""
    val base = stringResource(R.string.vitals_progress_source_label, sourceLabel)
    return if (multipleSources) {
        stringResource(R.string.vitals_progress_several_apps, base)
    } else {
        base
    }
}

@Composable
private fun formatDurationText(parts: DurationParts): String {
    return if (parts.hours > 0L) {
        stringResource(R.string.vitals_duration_hours_minutes, parts.hours, parts.minutes)
    } else {
        stringResource(R.string.vitals_duration_minutes, parts.minutes)
    }
}

@Composable
private fun metricDisplayName(metric: VitalsMetricType): String {
    val resId = when (metric) {
        VitalsMetricType.SLEEP -> R.string.vitals_metric_sleep
        VitalsMetricType.HEART_RATE -> R.string.vitals_metric_heart_rate
        VitalsMetricType.RESTING_HEART_RATE -> R.string.vitals_metric_resting_hr
        VitalsMetricType.HRV -> R.string.vitals_metric_hrv
        VitalsMetricType.OXYGEN_SATURATION -> R.string.vitals_metric_spo2
        VitalsMetricType.RESPIRATORY_RATE -> R.string.vitals_metric_resp_rate
        VitalsMetricType.BODY_TEMPERATURE -> R.string.vitals_metric_body_temp
        VitalsMetricType.BLOOD_PRESSURE -> R.string.vitals_metric_blood_pressure
        VitalsMetricType.BLOOD_GLUCOSE -> R.string.vitals_metric_blood_glucose
    }
    return stringResource(resId)
}
