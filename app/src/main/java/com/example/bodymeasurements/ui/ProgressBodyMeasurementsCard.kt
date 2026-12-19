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
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.WorkoutFitnessApplication
import com.example.bodymeasurements.data.BodyMeasurementRepository
import com.example.bodymeasurements.domain.BodyMeasurementFormatting
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.MeasurementDisplayUnitConfig
import com.example.di.AppViewModelProvider
import com.example.settings.data.AppSettings
import com.example.ui.theme.CardBorderWidth
import com.example.ui.theme.CardElevation
import com.example.ui.theme.CardShape
import com.example.ui.theme.LocalLeafTokens
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.Spacing12
import com.example.ui.theme.Spacing4
import com.example.ui.theme.Spacing8
import com.example.ui.theme.leafButtonShape
import com.example.ui.theme.leafCardBorder
import com.example.ui.theme.leafCardColors
import com.example.ui.theme.leafCardShape
import com.example.ui.theme.leafOutlinedButtonBorder
import com.example.ui.theme.leafOutlinedButtonColors
import com.example.ui.theme.leafPick
import com.example.util.PinnedLocaleFormatters
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class ProgressBodyMeasurementSummaryItem(
    val metricType: BodyMeasurementMetricType,
    val valueCanonical: Double,
    val epochDay: Long
)

data class ProgressBodyMeasurementsCardUiState(
    val recentMetrics: List<ProgressBodyMeasurementSummaryItem> = emptyList(),
    val unitConfig: MeasurementDisplayUnitConfig = MeasurementDisplayUnitConfig(),
    val todayEpochDay: Long = LocalDate.now().toEpochDay()
)

class ProgressBodyMeasurementsCardViewModel(
    repository: BodyMeasurementRepository,
    appSettings: AppSettings,
    private val clock: Clock = Clock.systemDefaultZone()
) : ViewModel() {

    val uiState: StateFlow<ProgressBodyMeasurementsCardUiState> = combine(
        repository.observeAllAdopted(),
        appSettings.profileSettings,
        appSettings.circumferenceUnit
    ) { records, profile, circumferenceUnit ->
        val recent = records
            .asSequence()
            .filter { it.metricType != BodyMeasurementMetricType.WEIGHT }
            .sortedWith(
                compareByDescending<com.example.bodymeasurements.domain.BodyMeasurementRecord> { it.measuredAtMs }
                    .thenByDescending { it.id }
            )
            .distinctBy { it.metricType }
            .take(MAX_SUMMARY_ITEMS)
            .map { rec ->
                ProgressBodyMeasurementSummaryItem(
                    metricType = rec.metricType,
                    valueCanonical = rec.valueCanonical,
                    epochDay = rec.epochDay
                )
            }
            .toList()
        ProgressBodyMeasurementsCardUiState(
            recentMetrics = recent,
            unitConfig = MeasurementDisplayUnitConfig(
                weightUnit = profile.weightUnit,
                heightUnit = profile.heightUnit,
                circumferenceUnit = circumferenceUnit
            ),
            todayEpochDay = LocalDate.now(clock).toEpochDay()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProgressBodyMeasurementsCardUiState(
            unitConfig = MeasurementDisplayUnitConfig(
                weightUnit = appSettings.profileSettings.value.weightUnit,
                heightUnit = appSettings.profileSettings.value.heightUnit,
                circumferenceUnit = appSettings.circumferenceUnit.value
            ),
            todayEpochDay = LocalDate.now(clock).toEpochDay()
        )
    )

    companion object {
        private const val MAX_SUMMARY_ITEMS = 3
    }
}

@Composable
fun ProgressBodyMeasurementsCard(
    onOpenBodyMeasurements: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val app = context.applicationContext as? WorkoutFitnessApplication
    if (app != null) {
        val cardViewModel: ProgressBodyMeasurementsCardViewModel = viewModel(factory = AppViewModelProvider.Factory)
        val uiState by cardViewModel.uiState.collectAsStateWithLifecycle()
        ProgressBodyMeasurementsCardContent(
            uiState = uiState,
            onOpenBodyMeasurements = onOpenBodyMeasurements,
            modifier = modifier
        )
    } else {
        ProgressBodyMeasurementsCardContent(
            uiState = ProgressBodyMeasurementsCardUiState(),
            onOpenBodyMeasurements = onOpenBodyMeasurements,
            modifier = modifier
        )
    }
}

@Composable
fun ProgressBodyMeasurementsCardContent(
    uiState: ProgressBodyMeasurementsCardUiState,
    onOpenBodyMeasurements: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardDescription = stringResource(R.string.body_meas_card_content_desc)
    val displayLocale = com.example.util.AppLocaleHolder.current
    val dateFormatter = remember(displayLocale) { PinnedLocaleFormatters.dateOfPattern("MMM d", displayLocale) }

    Card(
        shape = leafPick(CardShape) { leafCardShape() },
        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
        border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outlineVariant)) { leafCardBorder() },
        elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) {
            CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation)
        },
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                role = Role.Button,
                onClickLabel = cardDescription,
                onClick = onOpenBodyMeasurements
            )
            .semantics { contentDescription = cardDescription }
            .testTag("progress_body_measurements_card")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing12, vertical = Spacing8)
        ) {
            val fontScale = LocalDensity.current.fontScale
            val useStacked = fontScale >= 1.4f || maxWidth < 250.dp

            if (useStacked) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing8),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BodyMeasurementsCardMetricsColumn(
                        uiState = uiState,
                        dateFormatter = dateFormatter,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = onOpenBodyMeasurements,
                        shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                        colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                        border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .testTag("progress_open_body_measurements_button")
                    ) {
                        Text(text = stringResource(R.string.body_meas_action_open))
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BodyMeasurementsCardMetricsColumn(
                        uiState = uiState,
                        dateFormatter = dateFormatter,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(Spacing8))
                    OutlinedButton(
                        onClick = onOpenBodyMeasurements,
                        shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                        colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                        border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .testTag("progress_open_body_measurements_button")
                    ) {
                        Text(text = stringResource(R.string.body_meas_action_open))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BodyMeasurementsCardMetricsColumn(
    uiState: ProgressBodyMeasurementsCardUiState,
    dateFormatter: DateTimeFormatter,
    modifier: Modifier = Modifier
) {
    val ftLabel = stringResource(R.string.body_meas_unit_ft)
    val inLabel = stringResource(R.string.body_meas_unit_in)

    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing4),
        modifier = modifier
    ) {
        Text(
            text = stringResource(R.string.body_meas_screen_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (uiState.recentMetrics.isEmpty()) {
            Text(
                text = stringResource(R.string.body_meas_nav_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("progress_body_measurements_empty_text")
            )
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing4),
                modifier = Modifier.fillMaxWidth()
            ) {
                uiState.recentMetrics.forEach { item ->
                    val metricName = stringResource(BodyMeasurementFormatting.metricNameResId(item.metricType))
                    val unitLabel = stringResource(BodyMeasurementFormatting.unitResId(item.metricType, uiState.unitConfig))
                    val formattedValue = BodyMeasurementFormatting.formatDisplayValue(
                        metricType = item.metricType,
                        canonicalValue = item.valueCanonical,
                        unitConfig = uiState.unitConfig,
                        unitLabel = unitLabel,
                        ftLabel = ftLabel,
                        inLabel = inLabel
                    )
                    val dateText = when (item.epochDay) {
                        uiState.todayEpochDay -> stringResource(R.string.label_today)
                        uiState.todayEpochDay - 1L -> stringResource(R.string.label_yesterday)
                        else -> LocalDate.ofEpochDay(item.epochDay).format(dateFormatter)
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing8),
                        verticalArrangement = Arrangement.spacedBy(Spacing4),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("progress_body_meas_item_${item.metricType.dbKey}")
                    ) {
                        Text(
                            text = metricName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        Text(
                            text = formattedValue,
                            style = leafPick(MaterialTheme.typography.bodyMedium) { LocalLeafTokens.current.monoMd },
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }
            }
        }
    }
}
