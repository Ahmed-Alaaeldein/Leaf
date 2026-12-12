package com.example.bodymeasurements.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.example.R
import com.example.bodymeasurements.domain.BodyMeasurementFormatting
import com.example.settings.data.CircumferenceUnit
import com.example.ui.theme.CardBorderWidth
import com.example.ui.theme.CardElevation
import com.example.ui.theme.CardShape
import com.example.ui.theme.LocalLeafTokens
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.Spacing16
import com.example.ui.theme.Spacing8
import com.example.ui.theme.leafCardBorder
import com.example.ui.theme.leafCardColors
import com.example.ui.theme.leafCardShape
import com.example.ui.theme.leafChipShape
import com.example.ui.theme.leafFilterChipBorder
import com.example.ui.theme.leafFilterChipColors
import com.example.ui.theme.leafPick

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BodyMeasurementsCircumferenceUnitCard(
    selectedUnit: CircumferenceUnit,
    onSelectUnit: (CircumferenceUnit) -> Unit
) {
    Card(
        shape = leafPick(CardShape) { leafCardShape() },
        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
        border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outlineVariant)) { leafCardBorder() },
        elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) {
            CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation)
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("body_meas_circumference_unit_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing8),
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing16)
        ) {
            Text(
                text = stringResource(R.string.body_meas_circumference_unit_label),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.body_meas_circumference_unit_helper),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing8),
                verticalArrangement = Arrangement.spacedBy(Spacing8),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = selectedUnit == CircumferenceUnit.CM,
                    onClick = { onSelectUnit(CircumferenceUnit.CM) },
                    label = { Text(stringResource(R.string.body_meas_circumference_unit_cm_option)) },
                    shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                    colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                    border = leafPick(
                        FilterChipDefaults.filterChipBorder(enabled = true, selected = selectedUnit == CircumferenceUnit.CM)
                    ) { leafFilterChipBorder(selectedUnit == CircumferenceUnit.CM) },
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .testTag("body_meas_circ_unit_cm")
                )
                FilterChip(
                    selected = selectedUnit == CircumferenceUnit.IN,
                    onClick = { onSelectUnit(CircumferenceUnit.IN) },
                    label = { Text(stringResource(R.string.body_meas_circumference_unit_in_option)) },
                    shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                    colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                    border = leafPick(
                        FilterChipDefaults.filterChipBorder(enabled = true, selected = selectedUnit == CircumferenceUnit.IN)
                    ) { leafFilterChipBorder(selectedUnit == CircumferenceUnit.IN) },
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .testTag("body_meas_circ_unit_in")
                )
            }
        }
    }
}

@Composable
internal fun BodyMeasurementsWaistToHipRatioCard(
    ratio: Double
) {
    Card(
        shape = leafPick(CardShape) { leafCardShape() },
        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
        border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outlineVariant)) { leafCardBorder() },
        elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) {
            CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation)
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("body_meas_whr_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing8),
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing16)
        ) {
            Text(
                text = stringResource(R.string.body_meas_metric_waist_to_hip_ratio),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = BodyMeasurementFormatting.formatWaistToHipRatio(ratio),
                style = leafPick(MaterialTheme.typography.titleLarge) { LocalLeafTokens.current.monoLg },
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("body_meas_whr_value")
            )
            Text(
                text = stringResource(R.string.body_meas_whr_helper),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("body_meas_whr_helper")
            )
        }
    }
}

@Composable
internal fun BodyMeasurementsSectionEmptyNote(
    text: String,
    testTag: String
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

