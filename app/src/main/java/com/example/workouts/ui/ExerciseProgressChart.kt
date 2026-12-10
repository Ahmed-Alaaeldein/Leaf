package com.example.workouts.ui

import com.example.util.PinnedLocaleFormatters
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.settings.domain.WeightUnit
import com.example.ui.theme.Spacing12
import com.example.ui.theme.Spacing16
import com.example.ui.theme.Spacing4
import com.example.ui.theme.Spacing8
import com.example.workoutlog.domain.formatWeightDisplay
import com.example.workouts.domain.ExerciseProgressChartData
import com.example.workouts.domain.ProgressChartMetric
import com.example.workouts.domain.ProgressChartScale
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

private const val PROGRESS_CHART_CANVAS_HEIGHT_DP = 160

@Composable
fun ExerciseProgressChartCard(
    chartData: ExerciseProgressChartData,
    chartScale: ProgressChartScale,
    weightUnit: WeightUnit,
    modifier: Modifier = Modifier
) {
    if (chartData.points.size < 2) return

    val metricLabel = stringResource(
        when (chartData.metric) {
            ProgressChartMetric.ESTIMATED_1RM -> R.string.exercise_records_estimated_1rm
            ProgressChartMetric.HEAVIEST_WEIGHT -> R.string.exercise_records_heaviest
            ProgressChartMetric.MOST_REPS_BODYWEIGHT -> R.string.exercise_records_most_reps_bw
        }
    )
    val unitLabel = when (chartData.metric) {
        ProgressChartMetric.MOST_REPS_BODYWEIGHT -> stringResource(R.string.exercise_chart_unit_reps)
        ProgressChartMetric.ESTIMATED_1RM,
        ProgressChartMetric.HEAVIEST_WEIGHT -> stringResource(
            if (weightUnit == WeightUnit.KG) R.string.unit_kg else R.string.unit_lb
        )
    }

    val formatValue: (Double) -> String = remember(chartData.metric, weightUnit) {
        { value ->
            when (chartData.metric) {
                ProgressChartMetric.MOST_REPS_BODYWEIGHT -> value.roundToInt().toString()
                ProgressChartMetric.ESTIMATED_1RM,
                ProgressChartMetric.HEAVIEST_WEIGHT -> formatWeightDisplay(value, weightUnit)
            }
        }
    }

    val dateFormatter = remember {
        PinnedLocaleFormatters.localizedDate(FormatStyle.SHORT)
    }
    val points = chartData.points
    val startDateLabel = remember(points.first().epochDay, dateFormatter) {
        dateFormatter.format(LocalDate.ofEpochDay(points.first().epochDay))
    }
    val endDateLabel = remember(points.last().epochDay, dateFormatter) {
        dateFormatter.format(LocalDate.ofEpochDay(points.last().epochDay))
    }

    val sessionsLabel = pluralStringResource(
        R.plurals.exercise_chart_sessions_count,
        points.size,
        points.size
    )
    val firstValStr = formatValue(points.first().value)
    val latestValStr = formatValue(points.last().value)
    val accessibilitySummary = stringResource(
        R.string.exercise_chart_accessibility_summary,
        metricLabel,
        sessionsLabel,
        firstValStr,
        latestValStr,
        unitLabel
    )

    val minValStr = formatValue(chartData.minVal)
    val maxValStr = formatValue(chartData.maxVal)
    val axisTopLabel = formatValue(chartScale.paddedMax)
    val axisBottomLabel = formatValue(chartScale.paddedMin)

    val lineColor = MaterialTheme.colorScheme.primary
    val dotCenterColor = MaterialTheme.colorScheme.surface
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = accessibilitySummary }
            .testTag("exercise_progress_chart_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing8),
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing16)
        ) {
            Text(
                text = stringResource(R.string.exercise_chart_header, metricLabel, unitLabel),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("exercise_progress_chart_title")
            )

            Text(
                text = stringResource(R.string.exercise_chart_range_summary, minValStr, maxValStr, unitLabel),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("exercise_progress_chart_range")
            )

            Spacer(modifier = Modifier.height(Spacing4))

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier
                        .height(PROGRESS_CHART_CANVAS_HEIGHT_DP.dp)
                        .padding(end = Spacing8)
                ) {
                    Text(
                        text = axisTopLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("exercise_progress_chart_y_max")
                    )
                    Text(
                        text = axisBottomLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("exercise_progress_chart_y_min")
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(PROGRESS_CHART_CANVAS_HEIGHT_DP.dp)
                        .testTag("exercise_progress_chart_canvas")
                        .drawWithCache {
                            val minV = chartScale.paddedMin
                            val maxV = chartScale.paddedMax
                            val ySpan = (maxV - minV).coerceAtLeast(0.0001)
                            val padH = 8.dp.toPx()
                            val padV = 10.dp.toPx()
                            val plotW = (size.width - (padH * 2f)).coerceAtLeast(1f)
                            val plotH = (size.height - (padV * 2f)).coerceAtLeast(1f)

                            val minDay = points.first().epochDay
                            val maxDay = points.last().epochDay
                            val daySpan = (maxDay - minDay).coerceAtLeast(1L)

                            val coords = ArrayList<Offset>(points.size)
                            for ((idx, pt) in points.withIndex()) {
                                val xNorm = if (maxDay == minDay) {
                                    idx.toFloat() / (points.size - 1).coerceAtLeast(1).toFloat()
                                } else {
                                    ((pt.epochDay - minDay).toDouble() / daySpan.toDouble()).toFloat()
                                }
                                val x = padH + (xNorm * plotW)
                                val yNorm = ((pt.value - minV) / ySpan).toFloat().coerceIn(0f, 1f)
                                val y = padV + ((1f - yNorm) * plotH)
                                coords.add(Offset(x, y))
                            }

                            val linePath = Path().apply {
                                coords.forEachIndexed { idx, offset ->
                                    if (idx == 0) moveTo(offset.x, offset.y)
                                    else lineTo(offset.x, offset.y)
                                }
                            }

                            val gridYPositions = chartScale.ticks.map { tick ->
                                val norm = ((tick - minV) / ySpan).toFloat().coerceIn(0f, 1f)
                                padV + ((1f - norm) * plotH)
                            }

                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
                            val gridStrokeWidth = 1.dp.toPx()
                            val lineStroke = Stroke(
                                width = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                            val outerDotRadius = 4.dp.toPx()
                            val innerDotRadius = 2.dp.toPx()

                            onDrawBehind {
                                for (gridY in gridYPositions) {
                                    drawLine(
                                        color = gridColor,
                                        start = Offset(0f, gridY),
                                        end = Offset(size.width, gridY),
                                        strokeWidth = gridStrokeWidth,
                                        pathEffect = dashEffect
                                    )
                                }
                                drawPath(
                                    path = linePath,
                                    color = lineColor,
                                    style = lineStroke
                                )
                                for (pt in coords) {
                                    drawCircle(
                                        color = lineColor,
                                        radius = outerDotRadius,
                                        center = pt
                                    )
                                    drawCircle(
                                        color = dotCenterColor,
                                        radius = innerDotRadius,
                                        center = pt
                                    )
                                }
                            }
                        }
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing12),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = startDateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("exercise_progress_chart_date_start")
                )
                Text(
                    text = endDateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("exercise_progress_chart_date_end")
                )
            }
            }
        }
    }
}
