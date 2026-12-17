package com.example.diary.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.diary.domain.SupplementUlStatus
import com.example.diary.domain.formatBreakdownPortion
import com.example.diary.domain.formatServingQuantity
import com.example.diary.domain.isOneServingLabel
import com.example.diary.domain.pluralQuantityForServing
import com.example.energy.domain.DiaryEnergyStatus
import com.example.foods.domain.SaltEquivalent
import com.example.hydration.domain.HydrationState
import com.example.hydration.ui.HydrationFormatting
import com.example.safety.ui.SafetyNotesSectionCard
import com.example.targets.domain.NutrientStatus
import com.example.ui.theme.*
import com.example.util.FoodLabelDisplay
import com.example.util.NutrientDisplayNames
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DayReportScreen(
    viewModel: DayReportViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToTargets: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onScreenResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var expandedCategories by rememberSaveable {
        mutableStateOf(setOf("General"))
    }

    var expandedNutrientKeys by rememberSaveable {
        mutableStateOf(setOf<String>())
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
                .testTag("day_report_screen")
        ) {
            // Header with Back button, Title & Date
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().testTag("day_report_header")
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .size(MinTouchTarget)
                        .testTag("day_report_back_button")
                ) {
                    LeafNavIconBox {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                Spacer(modifier = Modifier.width(Spacing8))

                Column {
                    Text(
                        text = stringResource(R.string.title_day_report),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("day_report_title")
                    )
                    Text(
                        text = uiState.formattedDate,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("day_report_date_subtitle")
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing16))

            if (uiState.isLoading) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else if (uiState.isEmpty) {
                // Empty day card
                Card(
                    shape = leafPick(CardShape) { leafCardShape() },
                    colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                    border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Spacing24)
                        .testTag("day_report_empty_card")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Spacing32)
                    ) {
                        Text(
                            text = stringResource(R.string.day_report_empty),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (uiState.hydrationState is HydrationState.Enabled) {
                    Card(
                        shape = leafPick(CardShape) { leafCardShape() },
                        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                        border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = Spacing16)
                    ) {
                        DayReportHydrationLine(
                            hydrationState = uiState.hydrationState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(Spacing16)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(Spacing16))
                }

                // Radar chart on empty day
                NutrientRadarSection(
                    radarData = uiState.radarChartData,
                    onNavigateToTargets = onNavigateToTargets
                )
            } else {
                // Top Card: Calories and Macros vs Targets
                Card(
                    shape = leafPick(CardShape) { leafCardShape() },
                    colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                    border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                    elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(LocalLeafTokens.current.cardElevation) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("day_report_summary_card")
                ) {
                    Column(modifier = Modifier.padding(Spacing16)) {
                        // Calories row
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.label_calories),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val calConsumedStr = String.format(Locale.US, "%.0f", uiState.totalCalories)
                            val calTargetStr = String.format(Locale.US, "%.0f", uiState.calorieTarget)
                            Text(
                                text = stringResource(R.string.day_report_calories_ratio, calConsumedStr, calTargetStr),
                                style = leafPick(MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) { LocalLeafTokens.current.monoMd },
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("day_report_calories_ratio")
                            )
                        }

                        Spacer(modifier = Modifier.height(Spacing8))
                        val calProgress = if (uiState.calorieTarget > 0) {
                            (uiState.totalCalories / uiState.calorieTarget).coerceIn(0.0, 1.0).toFloat()
                        } else 0f
                        LinearProgressIndicator(
                            progress = { calProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(leafPick(RoundedCornerShape(4.dp)) { leafProgressShape() })
                                .testTag("day_report_calories_progress"),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = leafPick(MaterialTheme.colorScheme.surfaceVariant) { leafProgressTrackColor() }
                        )

                        Spacer(modifier = Modifier.height(Spacing12))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(Spacing12))

                        val macroColors = LocalMacroColors.current
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Spacing8),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Protein
                            MacroSummaryItem(
                                label = stringResource(R.string.label_protein),
                                consumedG = uiState.totalProtein,
                                targetG = uiState.proteinTarget,
                                color = macroColors.protein,
                                testTag = "day_report_protein_summary",
                                modifier = Modifier.weight(1f)
                            )
                            // Carbs
                            MacroSummaryItem(
                                label = stringResource(R.string.label_carbs),
                                consumedG = uiState.totalCarbs,
                                targetG = uiState.carbsTarget,
                                color = macroColors.carbs,
                                testTag = "day_report_carbs_summary",
                                modifier = Modifier.weight(1f)
                            )
                            // Fat
                            MacroSummaryItem(
                                label = stringResource(R.string.label_fat),
                                consumedG = uiState.totalFat,
                                targetG = uiState.fatTarget,
                                color = macroColors.fat,
                                testTag = "day_report_fat_summary",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (uiState.energy != null && uiState.energy?.status != DiaryEnergyStatus.OFF) {
                            Spacer(modifier = Modifier.height(Spacing12))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(Spacing12))
                            DiaryEnergyLine(
                                energy = uiState.energy,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (uiState.hydrationState is HydrationState.Enabled) {
                            Spacer(modifier = Modifier.height(Spacing12))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(Spacing12))
                            DayReportHydrationLine(
                                hydrationState = uiState.hydrationState,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(Spacing16))
                        OutlinedButton(
                            onClick = onNavigateToTargets,
                            shape = leafPick(ButtonDefaults.outlinedShape) { leafButtonShape() },
                            colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                            border = leafPick(ButtonDefaults.outlinedButtonBorder(enabled = true)) { leafOutlinedButtonBorder() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("day_report_edit_targets_button")
                        ) {
                            Text(text = stringResource(R.string.action_edit_targets))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing16))

                // Nutrient Radar Chart (below summary card, above category lists)
                NutrientRadarSection(
                    radarData = uiState.radarChartData,
                    onNavigateToTargets = onNavigateToTargets
                )

                // Orphaned Entries Notice (if any)
                if (uiState.orphanEntriesCount > 0) {
                    Spacer(modifier = Modifier.height(Spacing12))
                    Card(
                        shape = leafPick(CardShape) { leafCardShape() },
                        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) { leafCardColors() },
                        border = leafPick<BorderStroke?>(null) { leafCardBorder() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("day_report_orphan_notice_card")
                    ) {
                        val notice = if (uiState.orphanEntriesCount == 1) {
                            stringResource(R.string.day_report_orphan_notice, uiState.orphanEntriesCount)
                        } else {
                            stringResource(R.string.day_report_orphans_notice, uiState.orphanEntriesCount)
                        }
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(Spacing12)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(Spacing16))

                uiState.safetyEvaluation?.let { safetyEval ->
                    if (safetyEval.triggeredNutrients.isNotEmpty() || safetyEval.triggeredIngredients.isNotEmpty()) {
                        SafetyNotesSectionCard(
                            triggeredNutrients = safetyEval.triggeredNutrients,
                            triggeredIngredients = safetyEval.triggeredIngredients,
                            showWatchSigns = safetyEval.showWatchSigns,
                            watchSigns = safetyEval.watchSigns,
                            watchSignsSources = safetyEval.watchSignsSources,
                            disclaimer = safetyEval.disclaimer,
                            adviceCodes = uiState.safetyAdviceCodes,
                            foodNamesById = uiState.safetyFoodNamesById,
                            collapsible = false,
                            cardTestTag = "day_report_safety_notes_card",
                            toggleTestTag = "day_report_safety_notes_header"
                        )
                        Spacer(modifier = Modifier.height(Spacing12))
                    }
                }

                // 6 Collapsible Category Cards
                uiState.categories.forEach { category ->
                    val isExpanded = category.group in expandedCategories
                    Card(
                        shape = leafPick(CardShape) { leafCardShape() },
                        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                        border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                        elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(LocalLeafTokens.current.cardElevation) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = Spacing12)
                            .testTag("day_report_category_${category.group}")
                    ) {
                        Column {
                            // Category Header
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedCategories = if (isExpanded) {
                                            expandedCategories - category.group
                                        } else {
                                            expandedCategories + category.group
                                        }
                                    }
                                    .padding(Spacing16)
                                    .testTag("category_header_${category.group}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Spacing8)
                                ) {
                                    Text(
                                        text = NutrientDisplayNames.groupName(category.group),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = stringResource(R.string.format_category_nutrients_count, category.nutrients.size),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.rotate(if (isExpanded) 180f else 0f)
                                )
                            }

                            if (isExpanded) {
                                Column(
                                    modifier = Modifier.padding(
                                        start = Spacing16,
                                        end = Spacing16,
                                        bottom = Spacing16
                                    )
                                ) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        thickness = DividerThickness,
                                        modifier = Modifier.padding(bottom = Spacing8)
                                    )

                                    category.nutrients.forEachIndexed { index, nutrient ->
                                        if (index > 0) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant,
                                                thickness = DividerThickness,
                                                modifier = Modifier.padding(vertical = Spacing8)
                                            )
                                        }
                                        val isNutrientExpanded = nutrient.nutrientKey in expandedNutrientKeys
                                        NutrientRow(
                                            nutrient = nutrient,
                                            isExpanded = isNutrientExpanded,
                                            onToggleExpand = {
                                                expandedNutrientKeys = if (isNutrientExpanded) {
                                                    expandedNutrientKeys - nutrient.nutrientKey
                                                } else {
                                                    expandedNutrientKeys + nutrient.nutrientKey
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing16))

                // Footer note
                Text(
                    text = stringResource(R.string.day_report_reference_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing8)
                        .testTag("day_report_footer")
                )

                Spacer(modifier = Modifier.height(Spacing32))
            }
        }
    }
}

@Composable
private fun NutrientRow(
    nutrient: DayReportNutrientUi,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand)
            .padding(vertical = Spacing4)
            .testTag("nutrient_row_${nutrient.nutrientKey}")
    ) {
        // Line 1: Name (+ star if highlighted) & total with unit
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = Spacing8)
            ) {
                if (nutrient.isHighlighted) {
                    Icon(
                        painter = painterResource(R.drawable.ic_star),
                        contentDescription = stringResource(R.string.targets_section_highlighted),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(16.dp)
                            .testTag("highlighted_star_${nutrient.nutrientKey}")
                    )
                    Spacer(modifier = Modifier.width(Spacing6))
                }
                Text(
                    text = NutrientDisplayNames.nutrientName(nutrient.nutrientKey, nutrient.name),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            val amountStr = if (nutrient.totalAmount >= 100.0) {
                String.format(Locale.US, "%.0f", nutrient.totalAmount)
            } else if (nutrient.totalAmount >= 10.0) {
                String.format(Locale.US, "%.1f", nutrient.totalAmount)
            } else {
                String.format(Locale.US, "%.2f", nutrient.totalAmount)
            }

            Text(
                text = stringResource(R.string.format_nutrient_value, amountStr, nutrient.unit),
                style = leafPick(MaterialTheme.typography.titleSmall) { LocalLeafTokens.current.monoSm },
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        val saltNum = if (nutrient.nutrientKey == "sodium_mg" && nutrient.reportingEntriesCount > 0) {
            SaltEquivalent.formatSaltGramsValue(nutrient.saltEquivalentGrams)
        } else {
            null
        }
        if (saltNum != null) {
            val saltValueText = stringResource(
                R.string.format_nutrient_value,
                saltNum,
                stringResource(R.string.unit_grams)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing2)
                    .semantics(mergeDescendants = true) {}
                    .testTag("salt_equivalent_row_sodium_mg")
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.label_salt_equivalent),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = Spacing8)
                    )
                    Text(
                        text = saltValueText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (nutrient.reportingEntriesCount < nutrient.totalAvailableEntriesCount) {
                    Text(
                        text = stringResource(
                            R.string.format_partial_coverage,
                            nutrient.reportingEntriesCount,
                            nutrient.totalAvailableEntriesCount
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        modifier = Modifier.testTag("salt_coverage_sodium_mg")
                    )
                }
            }
        }

        // Line 2 (only if target exists)
        if (nutrient.target != null && nutrient.evaluation.percent != null) {
            Spacer(modifier = Modifier.height(Spacing4))
            val percentInt = nutrient.evaluation.percent.roundToInt()
            val targetStr = if (nutrient.target >= 100.0) {
                String.format(Locale.US, "%.0f", nutrient.target)
            } else if (nutrient.target >= 10.0) {
                String.format(Locale.US, "%.1f", nutrient.target)
            } else {
                String.format(Locale.US, "%.2f", nutrient.target)
            }

            val percentText = if (nutrient.evaluation.isMinimum) {
                stringResource(R.string.day_report_at_least_percent_of_target, percentInt, targetStr, nutrient.unit)
            } else {
                stringResource(R.string.day_report_percent_of_target, percentInt, targetStr, nutrient.unit)
            }

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = percentText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("percent_text_${nutrient.nutrientKey}")
                )

                if (nutrient.evaluation.status == NutrientStatus.OVER_MAX) {
                    val flagText = if (nutrient.ulName == "CDRR") {
                        stringResource(R.string.day_report_above_cdrr)
                    } else {
                        stringResource(R.string.day_report_over_max)
                    }
                    Text(
                        text = flagText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("over_max_flag_${nutrient.nutrientKey}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing4))
            val barProgress = (nutrient.evaluation.percent / 100.0).coerceIn(0.0, 1.0).toFloat()
            LinearProgressIndicator(
                progress = { barProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(leafPick(RoundedCornerShape(3.dp)) { leafProgressShape() })
                    .testTag("nutrient_bar_${nutrient.nutrientKey}"),
                color = if (nutrient.evaluation.status == NutrientStatus.OVER_MAX) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                trackColor = leafPick(MaterialTheme.colorScheme.surfaceVariant) { leafProgressTrackColor() }
            )
        }

        // Supplement subtotal line in collapsed row
        if (nutrient.supplementSubtotal > 0.0) {
            Spacer(modifier = Modifier.height(Spacing2))
            val subtotalStr = if (nutrient.supplementSubtotal >= 100.0) {
                String.format(Locale.US, "%.0f", nutrient.supplementSubtotal)
            } else if (nutrient.supplementSubtotal >= 10.0) {
                String.format(Locale.US, "%.1f", nutrient.supplementSubtotal)
            } else {
                String.format(Locale.US, "%.2f", nutrient.supplementSubtotal)
            }

            val suppEval = nutrient.supplementUlEvaluation
            val hasUlComparison = suppEval != null && (suppEval.status == SupplementUlStatus.BELOW_UL || suppEval.status == SupplementUlStatus.ABOVE_UL)
            val maxVal = nutrient.max

            val suppText = if (hasUlComparison && maxVal != null && suppEval.percentage != null) {
                val maxStr = if (maxVal >= 100.0) String.format(Locale.US, "%.0f", maxVal)
                else if (maxVal >= 10.0) String.format(Locale.US, "%.1f", maxVal)
                else String.format(Locale.US, "%.2f", maxVal)
                stringResource(
                    R.string.day_report_supplement_subtotal_with_ul,
                    subtotalStr,
                    nutrient.unit,
                    suppEval.percentage.roundToInt(),
                    maxStr
                )
            } else {
                stringResource(R.string.day_report_supplement_subtotal_plain, subtotalStr, nutrient.unit)
            }

            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                val isAboveUl = suppEval?.isAboveUl == true
                val subtotalColor = if (isAboveUl) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }

                Text(
                    text = suppText,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtotalColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("supplement_subtotal_${nutrient.nutrientKey}")
                )

                if (isAboveUl) {
                    Spacer(modifier = Modifier.height(Spacing2))
                    Text(
                        text = stringResource(R.string.day_report_supplement_above_ul),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("supplement_above_ul_${nutrient.nutrientKey}")
                    )
                }
            }
        }

        // Coverage subtitle if partial coverage
        if (nutrient.reportingEntriesCount < nutrient.totalAvailableEntriesCount) {
            Spacer(modifier = Modifier.height(Spacing2))
            Text(
                text = stringResource(
                    R.string.day_report_partial_coverage_format,
                    stringResource(R.string.day_report_some_foods_no_data),
                    nutrient.reportingEntriesCount,
                    nutrient.totalAvailableEntriesCount
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.testTag("coverage_${nutrient.nutrientKey}")
            )
        }

        // Expanded Breakdown per contributing food
        AnimatedVisibility(visible = isExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing8, start = Spacing12)
                    .testTag("breakdown_${nutrient.nutrientKey}")
            ) {
                // Supplement-only upper limit note
                val suppEval = nutrient.supplementUlEvaluation
                if (suppEval?.status == SupplementUlStatus.NO_SUPPLEMENTS) {
                    Text(
                        text = stringResource(R.string.day_report_supplement_no_supplements_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        modifier = Modifier
                            .padding(bottom = Spacing4)
                            .testTag("supplement_only_note_${nutrient.nutrientKey}")
                    )
                } else if (nutrient.isDefaultMax && nutrient.ulScope == "supplement_only") {
                    Text(
                        text = stringResource(R.string.day_report_supplement_only_ul),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        modifier = Modifier
                            .padding(bottom = Spacing4)
                            .testTag("supplement_only_note_${nutrient.nutrientKey}")
                    )
                }

                if (nutrient.nutrientKey in com.example.diary.domain.SUPPLEMENT_UL_EXEMPT_KEYS) {
                    Text(
                        text = stringResource(R.string.day_report_folate_supplement_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        modifier = Modifier
                            .padding(bottom = Spacing4)
                            .testTag("folate_supplement_note")
                    )
                }

                // Water note
                if (nutrient.nutrientKey == "water_g") {
                    Text(
                        text = stringResource(R.string.day_report_water_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        modifier = Modifier
                            .padding(bottom = Spacing4)
                            .testTag("water_note_${nutrient.nutrientKey}")
                    )
                }

                nutrient.contributions.forEach { contrib ->
                    val contribStr = if (contrib.contributionAmount >= 10.0) {
                        String.format(Locale.US, "%.1f", contrib.contributionAmount)
                    } else {
                        String.format(Locale.US, "%.2f", contrib.contributionAmount)
                    }
                    val portionText = if (contrib.servingLabel.isNotEmpty()) {
                        val displayServingLabel = if (contrib.isSupplement && isOneServingLabel(contrib.servingLabel)) {
                            contrib.servingLabel
                        } else {
                            FoodLabelDisplay.portion(contrib.servingLabel)
                        }
                        formatBreakdownPortion(
                            quantity = contrib.servingAmount,
                            label = displayServingLabel,
                            grams = contrib.grams,
                            multiplierFormat = stringResource(R.string.day_report_breakdown_portion_multiplier),
                            standardFormat = stringResource(R.string.day_report_breakdown_portion_standard),
                            isSupplement = contrib.isSupplement,
                            multiplierNoGramsFormat = stringResource(R.string.format_serving_multiplier_no_grams),
                            standardNoGramsFormat = stringResource(R.string.format_serving_standard_no_grams),
                            supplementOneServingFormatted = pluralStringResource(
                                R.plurals.format_serving_count,
                                pluralQuantityForServing(contrib.servingAmount),
                                formatServingQuantity(contrib.servingAmount)
                            )
                        )
                    } else {
                        contrib.loggedAmountDisplay
                    }
                    Text(
                        text = stringResource(
                            R.string.day_report_contribution_line,
                            contrib.foodName,
                            portionText,
                            contribStr,
                            nutrient.unit
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = Spacing2)
                    )
                }

                nutrient.noDataFoodNames.forEach { noDataFood ->
                    Text(
                        text = stringResource(R.string.format_no_data_food, noDataFood),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.padding(vertical = Spacing2)
                    )
                }
            }
        }
    }
}

@Composable
private fun MacroSummaryItem(
    label: String,
    consumedG: Double,
    targetG: Double,
    color: androidx.compose.ui.graphics.Color,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.testTag(testTag)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(MacroColorDotSize)
                    .background(color = color, shape = CircleShape)
            )
            Spacer(modifier = Modifier.width(Spacing6))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(Spacing4))
        Text(
            text = stringResource(
                R.string.format_macro_ratio,
                String.format(Locale.US, "%.0f", consumedG),
                String.format(Locale.US, "%.0f", targetG)
            ),
            style = leafPick(MaterialTheme.typography.titleSmall) { LocalLeafTokens.current.monoSm },
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(Spacing4))
        val macroProgress = if (targetG > 0) (consumedG / targetG).coerceIn(0.0, 1.0).toFloat() else 0f
        LinearProgressIndicator(
            progress = { macroProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(leafPick(RoundedCornerShape(3.dp)) { leafProgressShape() }),
            color = color,
            trackColor = leafPick(MaterialTheme.colorScheme.surfaceVariant) { leafProgressTrackColor() }
        )
    }
}

@Composable
private fun DayReportHydrationLine(
    hydrationState: HydrationState,
    modifier: Modifier = Modifier
) {
    val enabled = hydrationState as? HydrationState.Enabled ?: return
    val unitLabel = stringResource(HydrationFormatting.unitLabelRes(enabled.unit))
    val loggedText = HydrationFormatting.formatVolume(enabled.progress.loggedMl, enabled.unit, unitLabel)
    val targetText = HydrationFormatting.formatVolume(enabled.progress.targetMl, enabled.unit, unitLabel)
    Text(
        text = stringResource(R.string.hydration_report_line_format, loggedText, targetText),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.testTag("day_report_hydration_line")
    )
}
