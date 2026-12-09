package com.example.settings.ui

import com.example.util.NumberInputNormalizer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.settings.domain.*
import com.example.ui.theme.*
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileEnergyScreen(
    viewModel: ProfileEnergyViewModel,
    onNavigateBack: () -> Unit,
    onTargetSaved: (message: String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ProfileEnergyEvent.SaveSuccess -> {
                    val msg = if (event.formatArg != null) {
                        context.getString(event.messageResId, event.formatArg)
                    } else {
                        context.getString(event.messageResId)
                    }
                    onTargetSaved(msg)
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing16, vertical = Spacing8),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = ScreenMaxWidth)
        ) {
            // Header with Back button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_energy_top_bar")
            ) {
                LeafNavIconBox {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .size(MinTouchTarget)
                            .testTag("profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                Spacer(modifier = Modifier.width(Spacing8))
                Text(
                    text = stringResource(R.string.title_profile_energy),
                    style = leafPick(MaterialTheme.typography.headlineMedium) { MaterialTheme.typography.headlineSmall },
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // CARD 1: About You
            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_about_you")
            ) {
                Column(modifier = Modifier.padding(Spacing16)) {
                    Text(
                        text = stringResource(R.string.label_about_you),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(Spacing12))

                    // Sex segmented control
                    Text(
                        text = stringResource(R.string.label_sex),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.sex_reason_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(Spacing4))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing8),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilterChip(
                            selected = uiState.sex == Sex.MALE,
                            onClick = { viewModel.onSexChanged(Sex.MALE) },
                            label = { Text(stringResource(R.string.label_male)) },
                            shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                            colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                            border = leafPick(FilterChipDefaults.filterChipBorder(enabled = true, selected = uiState.sex == Sex.MALE)) { leafFilterChipBorder(uiState.sex == Sex.MALE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sex_male_chip")
                        )
                        FilterChip(
                            selected = uiState.sex == Sex.FEMALE,
                            onClick = { viewModel.onSexChanged(Sex.FEMALE) },
                            label = { Text(stringResource(R.string.label_female)) },
                            shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                            colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                            border = leafPick(FilterChipDefaults.filterChipBorder(enabled = true, selected = uiState.sex == Sex.FEMALE)) { leafFilterChipBorder(uiState.sex == Sex.FEMALE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sex_female_chip")
                        )
                    }

                    Spacer(modifier = Modifier.height(Spacing12))

                    // Age Field
                    OutlinedTextField(
                        value = uiState.ageText,
                        onValueChange = viewModel::onAgeChanged,
                        label = { Text(stringResource(R.string.label_age)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = uiState.ageErrorRes != null,
                        supportingText = uiState.ageErrorRes?.let { { Text(stringResource(it)) } },
                        singleLine = true,
                        shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                        colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("age_input_field")
                    )

                    Spacer(modifier = Modifier.height(Spacing8))

                    // Height Field
                    if (uiState.heightUnit == HeightUnit.CM) {
                        OutlinedTextField(
                            value = uiState.heightText,
                            onValueChange = viewModel::onHeightChanged,
                            label = {
                                Text(
                                    stringResource(
                                        R.string.format_label_with_unit,
                                        stringResource(R.string.label_height),
                                        stringResource(R.string.unit_cm)
                                    )
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            isError = uiState.heightErrorRes != null,
                            supportingText = uiState.heightErrorRes?.let { { Text(stringResource(it)) } },
                            singleLine = true,
                            shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                            colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("height_input_field")
                        )
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Spacing8),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = uiState.heightFeetText,
                                onValueChange = viewModel::onHeightFeetChanged,
                                label = { Text(stringResource(R.string.label_height_feet)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                isError = uiState.heightErrorRes != null,
                                singleLine = true,
                                shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                                colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("height_feet_field")
                            )
                            OutlinedTextField(
                                value = uiState.heightInchesText,
                                onValueChange = viewModel::onHeightInchesChanged,
                                label = { Text(stringResource(R.string.label_height_inches)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                isError = uiState.heightErrorRes != null,
                                singleLine = true,
                                shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                                colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("height_inches_field")
                            )
                        }
                        if (uiState.heightErrorRes != null) {
                            Text(
                                text = stringResource(uiState.heightErrorRes!!),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = Spacing4, start = Spacing16)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(Spacing8))

                    // Weight Field
                    val weightUnitLabel = if (uiState.weightUnit == WeightUnit.KG) {
                        stringResource(R.string.unit_kg)
                    } else {
                        stringResource(R.string.unit_lb)
                    }
                    OutlinedTextField(
                        value = uiState.weightText,
                        onValueChange = viewModel::onWeightChanged,
                        label = {
                            Text(
                                stringResource(
                                    R.string.format_label_with_unit,
                                    stringResource(R.string.label_weight),
                                    weightUnitLabel
                                )
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = uiState.weightErrorRes != null,
                        supportingText = uiState.weightErrorRes?.let { { Text(stringResource(it)) } },
                        singleLine = true,
                        shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                        colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weight_input_field")
                    )

                    Spacer(modifier = Modifier.height(Spacing8))

                    // Body Fat % Field (Optional)
                    OutlinedTextField(
                        value = uiState.bodyFatText,
                        onValueChange = viewModel::onBodyFatChanged,
                        label = { Text(stringResource(R.string.label_body_fat)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = uiState.bodyFatErrorRes != null,
                        supportingText = {
                            if (uiState.bodyFatErrorRes != null) {
                                Text(stringResource(uiState.bodyFatErrorRes!!))
                            } else {
                                Text(stringResource(R.string.note_body_fat_accuracy))
                            }
                        },
                        singleLine = true,
                        shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                        colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("body_fat_input_field")
                    )

                    Spacer(modifier = Modifier.height(Spacing12))

                    // BMR Formula Selection
                    Text(
                        text = stringResource(R.string.label_bmr_formula),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(Spacing4))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing8),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilterChip(
                            selected = uiState.bmrFormula == BmrFormula.MIFFLIN_ST_JEOR,
                            onClick = { viewModel.onBmrFormulaChanged(BmrFormula.MIFFLIN_ST_JEOR) },
                            label = { Text(stringResource(R.string.formula_mifflin)) },
                            shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                            colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                            border = leafPick(FilterChipDefaults.filterChipBorder(enabled = true, selected = uiState.bmrFormula == BmrFormula.MIFFLIN_ST_JEOR)) { leafFilterChipBorder(uiState.bmrFormula == BmrFormula.MIFFLIN_ST_JEOR) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("formula_mifflin_chip")
                        )
                        FilterChip(
                            selected = uiState.bmrFormula == BmrFormula.KATCH_MCARDLE,
                            onClick = { viewModel.onBmrFormulaChanged(BmrFormula.KATCH_MCARDLE) },
                            enabled = uiState.isBodyFatValid,
                            label = { Text(stringResource(R.string.formula_katch)) },
                            shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                            colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                            border = leafPick(FilterChipDefaults.filterChipBorder(enabled = uiState.isBodyFatValid, selected = uiState.bmrFormula == BmrFormula.KATCH_MCARDLE)) { leafFilterChipBorder(uiState.bmrFormula == BmrFormula.KATCH_MCARDLE, enabled = uiState.isBodyFatValid) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("formula_katch_chip")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // CARD 2: Activity Level
            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_activity_level")
            ) {
                Column(modifier = Modifier.padding(Spacing16)) {
                    Text(
                        text = stringResource(R.string.label_activity_level),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(Spacing8))

                    val activeLevels = listOf(
                        ActivityLevel.NO_ACTIVITY,
                        ActivityLevel.SEDENTARY,
                        ActivityLevel.LIGHTLY_ACTIVE,
                        ActivityLevel.MODERATELY_ACTIVE,
                        ActivityLevel.VERY_ACTIVE,
                        ActivityLevel.CUSTOM
                    )

                    val customActivityKcal = NumberInputNormalizer.parseDoubleOrNull(uiState.customActivityKcalText)
                    activeLevels.forEach { level ->
                        ActivityLevelRow(
                            level = level,
                            isSelected = uiState.activityLevel == level,
                            calculatedBmr = uiState.calculatedBmr,
                            customActivityKcal = customActivityKcal,
                            onClick = { viewModel.onActivityLevelChanged(level) }
                        )
                    }

                    if (uiState.activityLevel == ActivityLevel.CUSTOM) {
                        Spacer(modifier = Modifier.height(Spacing8))
                        OutlinedTextField(
                            value = uiState.customActivityKcalText,
                            onValueChange = viewModel::onCustomActivityChanged,
                            label = { Text(stringResource(R.string.label_custom_activity_kcal)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = uiState.customActivityErrorRes != null,
                            supportingText = uiState.customActivityErrorRes?.let { { Text(stringResource(it)) } },
                            singleLine = true,
                            shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                            colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_activity_kcal_field")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // CARD 3: Weight Goal
            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_weight_goal")
            ) {
                Column(modifier = Modifier.padding(Spacing16)) {
                    Text(
                        text = stringResource(R.string.label_weight_goal),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(Spacing12))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing8),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WeightGoal.entries.forEach { goal ->
                            val labelRes = when (goal) {
                                WeightGoal.MAINTAIN -> R.string.goal_maintain
                                WeightGoal.GAIN -> R.string.goal_gain
                                WeightGoal.LOSE -> R.string.goal_lose
                            }
                            FilterChip(
                                selected = uiState.goal == goal,
                                onClick = { viewModel.onGoalChanged(goal) },
                                label = { Text(stringResource(labelRes)) },
                                shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                                colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                                border = leafPick(FilterChipDefaults.filterChipBorder(enabled = true, selected = uiState.goal == goal)) { leafFilterChipBorder(uiState.goal == goal) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("goal_chip_${goal.name.lowercase()}")
                            )
                        }
                    }

                    if (uiState.goal != WeightGoal.MAINTAIN) {
                        Spacer(modifier = Modifier.height(Spacing12))
                        Text(
                            text = stringResource(R.string.label_rate_per_week),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(Spacing4))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Spacing8),
                            verticalArrangement = Arrangement.spacedBy(Spacing4),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            EnergyValidationConstants.GOAL_RATES_KG_PER_WEEK.forEach { rateKg ->
                                val isSelected = uiState.goalRateKgPerWeek == rateKg
                                val labelText = if (uiState.weightUnit == WeightUnit.KG) {
                                    stringResource(R.string.format_kg_per_week, rateKg.toString())
                                } else {
                                    val rateLb = UnitConverters.kgToLb(rateKg)
                                    stringResource(R.string.format_lb_per_week, String.format(Locale.US, "%.2f", rateLb))
                                }

                                FilterChip(
                                    selected = isSelected,
                                    onClick = { viewModel.onGoalRateChanged(rateKg) },
                                    label = { Text(labelText) },
                                    shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                                    colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                                    border = leafPick(FilterChipDefaults.filterChipBorder(enabled = true, selected = isSelected)) { leafFilterChipBorder(isSelected) },
                                    modifier = Modifier.testTag("rate_chip_${rateKg.toString().replace('.', '_')}")
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // CARD 4: How this is calculated
            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_how_calculated")
            ) {
                Column(modifier = Modifier.padding(Spacing16)) {
                    Text(
                        text = stringResource(R.string.label_how_calculated),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(Spacing8))

                    Text(
                        text = stringResource(R.string.how_calculated_explanation),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(Spacing12))

                    val breakdownText = uiState.breakdownModel?.let { model ->
                        ActivityLevelFormatter.formatBreakdown(
                            com.example.util.LocaleHelper.localized(context).resources,
                            model
                        )
                    }.orEmpty()
                    if (breakdownText.isNotBlank()) {
                        Text(
                            text = breakdownText,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("profile_energy_breakdown_text")
                        )
                        Spacer(modifier = Modifier.height(Spacing12))
                    }

                    if (uiState.calculatedTarget != null) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.label_energy_maintain),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    R.string.format_kcal_int,
                                    uiState.calculatedTdee?.roundToInt() ?: 0
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (uiState.goalAdjustmentKcal != null && uiState.goal != WeightGoal.MAINTAIN) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.label_goal_adjustment),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val adj = uiState.goalAdjustmentKcal!!.roundToInt()
                                val adjStr = if (adj > 0) {
                                    stringResource(R.string.format_goal_adjustment_plus_kcal, adj)
                                } else {
                                    stringResource(R.string.format_kcal_int, adj)
                                }
                                Text(
                                    text = adjStr,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.label_daily_target),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(
                                    R.string.format_kcal_int,
                                    uiState.calculatedTarget?.roundToInt() ?: 0
                                ),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(Spacing8))
                        Text(
                            text = stringResource(R.string.goal_estimate_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Safety Warning Card (if isBelowBmr)
            if (uiState.isBelowBmr) {
                Spacer(modifier = Modifier.height(Spacing16))
                Card(
                    shape = leafPick(CardShape) { leafCardShape() },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    border = BorderStroke(LocalLeafTokens.current.cardBorderWidth, MaterialTheme.colorScheme.error),
                    elevation = CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("warning_below_bmr_card")
                ) {
                    Column(modifier = Modifier.padding(Spacing16)) {
                        Text(
                            text = stringResource(R.string.warning_below_bmr),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.height(Spacing8))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = uiState.confirmedBelowBmr,
                                onCheckedChange = viewModel::onConfirmBelowBmrChanged,
                                modifier = Modifier.testTag("confirm_below_bmr_checkbox")
                            )
                            Spacer(modifier = Modifier.width(Spacing8))
                            Text(
                                text = stringResource(R.string.action_confirm_below_bmr),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing24))

            // Main Action Buttons
            val isButtonEnabled = uiState.isValid && (!uiState.isBelowBmr || uiState.confirmedBelowBmr)
            val targetStr = uiState.calculatedTarget?.roundToInt()?.toString() ?: stringResource(R.string.placeholder_en_dash)

            Button(
                onClick = viewModel::onSaveTargetClicked,
                enabled = isButtonEnabled,
                shape = leafPick(CardShape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) { leafPrimaryButtonColors() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("use_target_button")
            ) {
                Text(
                    text = stringResource(R.string.action_use_target, targetStr),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Spacer(modifier = Modifier.height(Spacing8))

            OutlinedButton(
                onClick = viewModel::onResetToDefaultClicked,
                shape = leafPick(CardShape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                border = leafPick(ButtonDefaults.outlinedButtonBorder(enabled = true)) { leafOutlinedButtonBorder() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reset_default_target_button")
            ) {
                Text(
                    text = stringResource(R.string.action_reset_target),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // Footer disclaimer
            Text(
                text = stringResource(R.string.profile_footer_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing8)
            )

            Spacer(modifier = Modifier.height(Spacing32))
        }
    }
}

@Composable
fun ActivityLevelRow(
    level: ActivityLevel,
    isSelected: Boolean,
    calculatedBmr: Double?,
    customActivityKcal: Double?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resources = com.example.util.LocaleHelper.localized(
        androidx.compose.ui.platform.LocalContext.current
    ).resources
    val titleRes = when (level) {
        ActivityLevel.NO_ACTIVITY -> R.string.activity_no_activity
        ActivityLevel.SEDENTARY -> R.string.activity_sedentary
        ActivityLevel.LIGHTLY_ACTIVE -> R.string.activity_light
        ActivityLevel.MODERATELY_ACTIVE -> R.string.activity_moderate
        ActivityLevel.VERY_ACTIVE -> R.string.activity_very
        ActivityLevel.CUSTOM -> R.string.activity_custom
    }
    val descRes = when (level) {
        ActivityLevel.NO_ACTIVITY -> R.string.activity_no_activity_desc
        ActivityLevel.SEDENTARY -> R.string.activity_sedentary_desc
        ActivityLevel.LIGHTLY_ACTIVE -> R.string.activity_light_desc
        ActivityLevel.MODERATELY_ACTIVE -> R.string.activity_moderate_desc
        ActivityLevel.VERY_ACTIVE -> R.string.activity_very_desc
        ActivityLevel.CUSTOM -> R.string.activity_custom_desc
    }
    val formulaText = ActivityLevelFormatter.formatFormula(
        resources = resources,
        level = level,
        customActivityKcal = customActivityKcal
    )
    val resultingKcalStr = ActivityLevelFormatter.formatDailyKcal(
        resources = resources,
        level = level,
        bmr = calculatedBmr,
        customActivityKcal = customActivityKcal
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clickable(onClick = onClick)
            .padding(vertical = Spacing8)
            .testTag("activity_level_row_${level.name.lowercase()}")
    ) {
        RadioButton(
            selected = isSelected,
            onClick = onClick
        )
        Spacer(modifier = Modifier.width(Spacing8))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("activity_title_${level.name.lowercase()}")
            )
            Text(
                text = formulaText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("activity_formula_${level.name.lowercase()}")
            )
            if (resultingKcalStr != null) {
                Text(
                    text = resultingKcalStr,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("activity_kcal_${level.name.lowercase()}")
                )
            }
            Text(
                text = stringResource(descRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("activity_desc_${level.name.lowercase()}")
            )
        }
    }
}
