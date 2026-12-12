package com.example.bodymeasurements.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.bodymeasurements.domain.BodyMeasurementFormatting
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.bodymeasurements.domain.MeasurementDisplayUnitConfig
import com.example.ui.theme.CardBorderWidth
import com.example.ui.theme.CardElevation
import com.example.ui.theme.CardShape
import com.example.ui.theme.LocalLeafTokens
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.Spacing12
import com.example.ui.theme.Spacing16
import com.example.ui.theme.Spacing4
import com.example.ui.theme.Spacing8
import com.example.ui.theme.leafButtonShape
import com.example.ui.theme.leafCardBorder
import com.example.ui.theme.leafCardColors
import com.example.ui.theme.leafCardShape
import com.example.ui.theme.leafChipShape
import com.example.ui.theme.leafOutlinedButtonBorder
import com.example.ui.theme.leafOutlinedButtonColors
import com.example.ui.theme.leafPick
import com.example.ui.theme.leafPrimaryButtonColors
import com.example.util.PinnedLocaleFormatters
import java.time.Instant
import java.time.ZoneId
import java.time.format.FormatStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BodyMeasurementsImportedSection(
    pendingRecords: List<BodyMeasurementRecord>,
    skippedImpossibleCount: Int,
    unitConfig: MeasurementDisplayUnitConfig,
    zoneId: ZoneId,
    onAdoptAll: () -> Unit,
    onAdoptSingle: (Long) -> Unit,
    onDismissSingle: (Long) -> Unit
) {
    val dateTimeFormatter = remember {
        PinnedLocaleFormatters.localizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    }
    val ftLabel = stringResource(R.string.body_meas_unit_ft)
    val inLabel = stringResource(R.string.body_meas_unit_in)

    Card(
        shape = leafPick(CardShape) { leafCardShape() },
        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
        border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
        elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) {
            CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation)
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("body_meas_imported_section")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing12),
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing16)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val useStacked = LocalDensity.current.fontScale >= 1.4f || maxWidth < 260.dp
                if (useStacked) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(Spacing8),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.body_meas_section_pending_imports),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (pendingRecords.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onAdoptAll,
                                shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                                colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                                border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                                modifier = Modifier
                                    .heightIn(min = MinTouchTarget)
                                    .testTag("body_meas_adopt_all_button")
                            ) {
                                Text(text = stringResource(R.string.body_meas_action_adopt_all))
                            }
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.body_meas_section_pending_imports),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = Spacing8)
                        )
                        if (pendingRecords.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onAdoptAll,
                                shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                                colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                                border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                                modifier = Modifier
                                    .heightIn(min = MinTouchTarget)
                                    .testTag("body_meas_adopt_all_button")
                            ) {
                                Text(text = stringResource(R.string.body_meas_action_adopt_all))
                            }
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.body_meas_adopt_all_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (skippedImpossibleCount > 0) {
                Text(
                    text = pluralStringResource(
                        R.plurals.body_meas_imported_skipped_count,
                        skippedImpossibleCount,
                        skippedImpossibleCount
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("body_meas_skipped_count_text")
                )
            }

            pendingRecords.forEachIndexed { idx, record ->
                if (idx > 0 || skippedImpossibleCount > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                val metricName = stringResource(BodyMeasurementFormatting.metricNameResId(record.metricType))
                val unitLabel = stringResource(BodyMeasurementFormatting.unitResId(record.metricType, unitConfig))
                val valueStr = BodyMeasurementFormatting.formatDisplayValue(
                    metricType = record.metricType,
                    canonicalValue = record.valueCanonical,
                    unitConfig = unitConfig,
                    unitLabel = unitLabel,
                    ftLabel = ftLabel,
                    inLabel = inLabel
                )
                val timeStr = Instant.ofEpochMilli(record.measuredAtMs).atZone(zoneId).format(dateTimeFormatter)
                val originLabel = record.sourceLabel ?: stringResource(R.string.body_meas_source_health_connect)

                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing4),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("body_meas_pending_row_${record.id}")
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing8),
                        verticalArrangement = Arrangement.spacedBy(Spacing4),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = metricName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        Text(
                            text = valueStr,
                            style = leafPick(MaterialTheme.typography.titleMedium) { LocalLeafTokens.current.monoMd },
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        if (record.isUnusual) {
                            Surface(
                                shape = leafPick(CardShape) { leafChipShape() },
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.testTag("body_meas_unusual_badge_${record.id}")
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
                        text = stringResource(
                            R.string.body_meas_date_and_source_format,
                            timeStr,
                            stringResource(R.string.body_meas_source_via_format, originLabel)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val adoptContentDesc = stringResource(R.string.body_meas_adopt_metric_content_desc, metricName)
                    val dismissContentDesc = stringResource(R.string.body_meas_dismiss_metric_content_desc, metricName)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing8),
                        verticalArrangement = Arrangement.spacedBy(Spacing4),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { onAdoptSingle(record.id) },
                            shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                            colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .semantics { contentDescription = adoptContentDesc }
                                .testTag("body_meas_adopt_${record.id}")
                        ) {
                            Text(text = stringResource(R.string.body_meas_action_adopt))
                        }
                        OutlinedButton(
                            onClick = { onDismissSingle(record.id) },
                            shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                            colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                            border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .semantics { contentDescription = dismissContentDesc }
                                .testTag("body_meas_dismiss_${record.id}")
                        ) {
                            Text(text = stringResource(R.string.body_meas_action_dismiss))
                        }
                    }
                }
            }
        }
    }
}
