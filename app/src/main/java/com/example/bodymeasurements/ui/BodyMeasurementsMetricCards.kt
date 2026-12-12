package com.example.bodymeasurements.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.bodymeasurements.domain.BodyMeasurementFormatting
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.bodymeasurements.domain.BodyMeasurementSourceType
import com.example.bodymeasurements.domain.MeasurementDisplayUnitConfig
import com.example.settings.data.CircumferenceUnit
import com.example.settings.domain.WeightUnit
import com.example.ui.theme.CardBorderWidth
import com.example.ui.theme.CardElevation
import com.example.ui.theme.CardShape
import com.example.ui.theme.LocalLeafTokens
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.Spacing16
import com.example.ui.theme.Spacing4
import com.example.ui.theme.Spacing8
import com.example.ui.theme.leafButtonShape
import com.example.ui.theme.leafCardBorder
import com.example.ui.theme.leafCardColors
import com.example.ui.theme.leafCardShape
import com.example.ui.theme.leafChipShape
import com.example.ui.theme.leafFilterChipBorder
import com.example.ui.theme.leafFilterChipColors
import com.example.ui.theme.leafOutlinedButtonBorder
import com.example.ui.theme.leafOutlinedButtonColors
import com.example.ui.theme.leafPick
import com.example.weight.data.WeightEntryEntity
import com.example.weight.domain.WeightFormatter
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun BodyMeasurementsWeightLinkCard(
    latestWeight: WeightEntryEntity?,
    weightUnit: WeightUnit,
    todayEpochDay: Long,
    dateFormatter: DateTimeFormatter,
    onOpenWeightLog: () -> Unit
) {
    val unitLabel = stringResource(
        if (weightUnit == WeightUnit.KG) R.string.unit_kg else R.string.unit_lb
    )

    Card(
        shape = leafPick(CardShape) { leafCardShape() },
        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
        border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outlineVariant)) { leafCardBorder() },
        elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) {
            CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation)
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.body_meas_action_open_weight_log),
                onClick = onOpenWeightLog
            )
            .testTag("body_meas_weight_link_card")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing16)
        ) {
            val useStacked = LocalDensity.current.fontScale >= 1.4f || maxWidth < 260.dp
            val infoColumn: @Composable (Modifier) -> Unit = { colMod ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing4),
                    modifier = colMod
                ) {
                    Text(
                        text = stringResource(R.string.body_meas_metric_weight),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (latestWeight == null) {
                        Text(
                            text = stringResource(R.string.progress_weight_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val dateText = when (latestWeight.date) {
                            todayEpochDay -> stringResource(R.string.label_today)
                            todayEpochDay - 1L -> stringResource(R.string.label_yesterday)
                            else -> LocalDate.ofEpochDay(latestWeight.date).format(dateFormatter)
                        }
                        Text(
                            text = stringResource(
                                R.string.progress_weight_latest_format,
                                WeightFormatter.formatWeightNumber(latestWeight.weightKg, weightUnit),
                                unitLabel
                            ),
                            style = leafPick(MaterialTheme.typography.titleLarge) { LocalLeafTokens.current.monoLg },
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = stringResource(R.string.body_meas_weight_link_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (useStacked) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing8),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    infoColumn(Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = onOpenWeightLog,
                        shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                        colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                        border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .testTag("body_meas_open_weight_log_button")
                    ) {
                        Text(text = stringResource(R.string.body_meas_action_open_weight_log))
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    infoColumn(Modifier.weight(1f).padding(end = Spacing8))
                    OutlinedButton(
                        onClick = onOpenWeightLog,
                        shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                        colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                        border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .testTag("body_meas_open_weight_log_button")
                    ) {
                        Text(text = stringResource(R.string.body_meas_action_open_weight_log))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BodyMeasurementMetricCard(
    metricType: BodyMeasurementMetricType,
    records: List<BodyMeasurementRecord>,
    unitConfig: MeasurementDisplayUnitConfig,
    isExpanded: Boolean,
    dateFormatter: DateTimeFormatter,
    onAddClick: () -> Unit,
    onToggleExpand: () -> Unit,
    onDeleteRecord: (BodyMeasurementRecord) -> Unit
) {
    val metricName = stringResource(BodyMeasurementFormatting.metricNameResId(metricType))
    val unitLabel = stringResource(BodyMeasurementFormatting.unitResId(metricType, unitConfig))
    val ftLabel = stringResource(R.string.body_meas_unit_ft)
    val inLabel = stringResource(R.string.body_meas_unit_in)
    val latest = records.firstOrNull()

    val addContentDesc = stringResource(R.string.body_meas_add_metric_content_desc, metricName)
    val disclaimerResId: Int? = when (metricType) {
        BodyMeasurementMetricType.HEIGHT,
        BodyMeasurementMetricType.BODY_FAT -> R.string.body_meas_profile_unchanged_note
        BodyMeasurementMetricType.BASAL_METABOLIC_RATE -> R.string.body_meas_bmr_note
        BodyMeasurementMetricType.VISCERAL_FAT_LEVEL -> R.string.body_meas_visceral_fat_helper
        else -> null
    }

    Card(
        shape = leafPick(CardShape) { leafCardShape() },
        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
        border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outlineVariant)) { leafCardBorder() },
        elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) {
            CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation)
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("body_meas_metric_card_${metricType.dbKey}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing8),
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing16)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val useStacked = LocalDensity.current.fontScale >= 1.4f || maxWidth < 260.dp
                val summaryBlock: @Composable (Modifier) -> Unit = { mod ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(Spacing4),
                        modifier = mod
                    ) {
                        Text(
                            text = metricName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (latest == null) {
                            Text(
                                text = stringResource(R.string.body_meas_empty_history),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val formattedValue = BodyMeasurementFormatting.formatDisplayValue(
                                metricType = metricType,
                                canonicalValue = latest.valueCanonical,
                                unitConfig = unitConfig,
                                unitLabel = unitLabel,
                                ftLabel = ftLabel,
                                inLabel = inLabel
                            )
                            val dateStr = LocalDate.ofEpochDay(latest.epochDay).format(dateFormatter)
                            val sourceText = formatSourceLabel(latest)
                            Text(
                                text = formattedValue,
                                style = leafPick(MaterialTheme.typography.titleLarge) { LocalLeafTokens.current.monoLg },
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("body_meas_latest_value_${metricType.dbKey}")
                            )
                            Text(
                                text = stringResource(R.string.body_meas_date_and_source_format, dateStr, sourceText),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (useStacked) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(Spacing8),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        summaryBlock(Modifier.fillMaxWidth())
                        OutlinedButton(
                            onClick = onAddClick,
                            shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                            colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                            border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .semantics { contentDescription = addContentDesc }
                                .testTag("body_meas_add_${metricType.dbKey}")
                        ) {
                            Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(Spacing4))
                            Text(text = stringResource(R.string.body_meas_action_add))
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        summaryBlock(Modifier.weight(1f).padding(end = Spacing8))
                        OutlinedButton(
                            onClick = onAddClick,
                            shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                            colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                            border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .semantics { contentDescription = addContentDesc }
                                .testTag("body_meas_add_${metricType.dbKey}")
                        ) {
                            Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(Spacing4))
                            Text(text = stringResource(R.string.body_meas_action_add))
                        }
                    }
                }
            }

            if (disclaimerResId != null) {
                Text(
                    text = stringResource(disclaimerResId),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("body_meas_note_${metricType.dbKey}")
                )
            }

            if (records.isNotEmpty()) {
                TextButton(
                    onClick = onToggleExpand,
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .testTag("body_meas_toggle_history_${metricType.dbKey}")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(Spacing4))
                    Text(
                        text = if (isExpanded) {
                            stringResource(R.string.body_meas_history_hide)
                        } else {
                            stringResource(R.string.body_meas_history_show_more, records.size)
                        }
                    )
                }

                if (isExpanded) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing8)) {
                        records.forEach { rec ->
                            val valText = BodyMeasurementFormatting.formatDisplayValue(
                                metricType = metricType,
                                canonicalValue = rec.valueCanonical,
                                unitConfig = unitConfig,
                                unitLabel = unitLabel,
                                ftLabel = ftLabel,
                                inLabel = inLabel
                            )
                            val dateStr = LocalDate.ofEpochDay(rec.epochDay).format(dateFormatter)
                            val sourceStr = formatSourceLabel(rec)

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("body_meas_history_item_${rec.id}")
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(Spacing4),
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = Spacing8)
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(Spacing8),
                                        verticalArrangement = Arrangement.spacedBy(Spacing4)
                                    ) {
                                        Text(
                                            text = valText,
                                            style = leafPick(MaterialTheme.typography.bodyMedium) { LocalLeafTokens.current.monoMd },
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (rec.isUnusual) {
                                            Surface(
                                                shape = leafPick(CardShape) { leafChipShape() },
                                                color = MaterialTheme.colorScheme.errorContainer
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.body_meas_badge_unusual),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.padding(horizontal = Spacing8, vertical = Spacing4)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.body_meas_date_and_source_format, dateStr, sourceStr),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!rec.note.isNullOrBlank()) {
                                        Text(
                                            text = rec.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteRecord(rec) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(MinTouchTarget)
                                        .testTag("body_meas_delete_${rec.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = stringResource(R.string.body_meas_delete_entry_content_desc, metricName),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun formatSourceLabel(record: BodyMeasurementRecord): String =
    when (record.sourceType) {
        BodyMeasurementSourceType.MANUAL -> {
            val label = record.sourceLabel
            if (!label.isNullOrBlank()) {
                stringResource(R.string.body_meas_source_manual_with_label, label)
            } else {
                stringResource(R.string.body_meas_source_manual)
            }
        }
        BodyMeasurementSourceType.HEALTH_CONNECT -> {
            val label = record.sourceLabel
            if (!label.isNullOrBlank()) {
                stringResource(R.string.body_meas_source_via_format, label)
            } else {
                stringResource(R.string.body_meas_source_health_connect)
            }
        }
    }
