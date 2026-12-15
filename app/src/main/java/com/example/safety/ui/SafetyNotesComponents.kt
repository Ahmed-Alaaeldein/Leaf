package com.example.safety.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.diary.data.MealType
import com.example.safety.domain.SafetyAdviceCode
import com.example.safety.domain.SafetyEvidence
import com.example.safety.domain.SafetyIngredientEntry
import com.example.safety.domain.SafetyNotesEngine
import com.example.safety.domain.SafetyOrgan
import com.example.safety.domain.SafetySource
import com.example.safety.domain.SafetyTier
import com.example.ui.theme.CardBorderWidth
import com.example.ui.theme.CardElevation
import com.example.ui.theme.CardShape
import com.example.ui.theme.DividerThickness
import com.example.ui.theme.LocalLeafTokens
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.Spacing12
import com.example.ui.theme.Spacing16
import com.example.ui.theme.Spacing4
import com.example.ui.theme.Spacing6
import com.example.ui.theme.Spacing8
import com.example.ui.theme.leafCardBorder
import com.example.ui.theme.leafCardColors
import com.example.ui.theme.leafCardShape
import com.example.ui.theme.leafPick
import com.example.ui.theme.leafTextFieldColors
import com.example.ui.theme.leafTextFieldShape
import com.example.util.PinnedLocaleFormatters
import kotlin.math.roundToInt

@Composable
internal fun safetyTierLabel(tier: SafetyTier): String = when (tier) {
    SafetyTier.HIGH -> stringResource(R.string.safety_tier_high)
    SafetyTier.CAUTION -> stringResource(R.string.safety_tier_caution)
    SafetyTier.INFO -> stringResource(R.string.safety_tier_info)
    SafetyTier.NONE -> ""
}

@Composable
internal fun safetyTierColors(tier: SafetyTier): Pair<Color, Color> = when (tier) {
    SafetyTier.HIGH -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    SafetyTier.CAUTION -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    SafetyTier.INFO -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    SafetyTier.NONE -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
internal fun safetyOrganLabel(organ: SafetyOrgan): String = when (organ) {
    SafetyOrgan.LIVER -> stringResource(R.string.safety_organ_liver)
    SafetyOrgan.KIDNEY -> stringResource(R.string.safety_organ_kidney)
    SafetyOrgan.NERVES -> stringResource(R.string.safety_organ_nerves)
    SafetyOrgan.DIGESTIVE -> stringResource(R.string.safety_organ_digestive)
    SafetyOrgan.HEART -> stringResource(R.string.safety_organ_heart)
    SafetyOrgan.OTHER -> stringResource(R.string.safety_organ_other)
}

@Composable
internal fun safetyEvidenceBadgeLabel(evidence: SafetyEvidence): String? = when (evidence) {
    SafetyEvidence.LIVERTOX_A -> stringResource(R.string.safety_evidence_livertox_a)
    SafetyEvidence.LIVERTOX_B -> stringResource(R.string.safety_evidence_livertox_b)
    SafetyEvidence.CASE_REPORTS_LISTING -> stringResource(R.string.safety_evidence_case_reports)
    else -> null
}

@Composable
private fun SafetyPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                color = containerColor,
                shape = RoundedCornerShape(Spacing4)
            )
            .padding(horizontal = Spacing8, vertical = Spacing4)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor
        )
    }
}

@Composable
fun SafetyDiaryEntryChip(
    chip: SafetyNotesEngine.SafetyDiaryChip,
    modifier: Modifier = Modifier
) {
    val label = safetyTierLabel(chip.tier)
    if (label.isEmpty()) return
    val (bg, fg) = safetyTierColors(chip.tier)
    val contentDesc = stringResource(R.string.safety_diary_chip_content_desc, label)
    Surface(
        shape = RoundedCornerShape(Spacing4),
        color = bg,
        modifier = modifier.semantics { contentDescription = contentDesc }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = Spacing6, vertical = 2.dp)
        )
    }
}

private fun openSafetyUrlSafely(
    uriHandler: UriHandler,
    context: Context,
    url: String
) {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return
    runCatching {
        uriHandler.openUri(trimmed)
    }.onFailure {
        runCatching {
            Toast.makeText(
                context,
                context.getString(R.string.safety_source_open_error),
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SafetyNotesSectionCard(
    triggeredNutrients: List<SafetyNotesEngine.TriggeredNutrientNote>,
    triggeredIngredients: List<SafetyNotesEngine.TriggeredIngredientNote>,
    showWatchSigns: Boolean,
    watchSigns: String?,
    watchSignsSources: List<SafetySource>,
    disclaimer: String,
    adviceCodes: Map<SafetyAdviceCode, String>,
    foodNamesById: Map<String, String> = emptyMap(),
    collapsible: Boolean = false,
    expanded: Boolean = true,
    onToggleExpand: () -> Unit = {},
    cardTestTag: String = "safety_notes_card",
    toggleTestTag: String = "safety_notes_header_toggle",
    modifier: Modifier = Modifier
) {
    val totalItems = triggeredNutrients.size + triggeredIngredients.size
    if (totalItems == 0) return

    val highestTier = (triggeredNutrients.map { it.effectiveTier } + triggeredIngredients.map { it.effectiveTier })
        .minByOrNull {
            when (it) {
                SafetyTier.HIGH -> 0
                SafetyTier.CAUTION -> 1
                SafetyTier.INFO -> 2
                SafetyTier.NONE -> 3
            }
        } ?: SafetyTier.INFO

    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    Card(
        shape = leafPick(CardShape) { leafCardShape() },
        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
        border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
        elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(LocalLeafTokens.current.cardElevation) },
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTestTag)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val headerModifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget)
                .let { base ->
                    if (collapsible) {
                        val actionDesc = stringResource(
                            if (expanded) R.string.safety_collapse_content_desc else R.string.safety_expand_content_desc
                        )
                        base
                            .clickable(
                                role = Role.Button,
                                onClickLabel = actionDesc,
                                onClick = onToggleExpand
                            )
                            .testTag(toggleTestTag)
                    } else {
                        base.testTag(toggleTestTag)
                    }
                }
                .padding(horizontal = Spacing16, vertical = Spacing12)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = headerModifier
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing8),
                    verticalArrangement = Arrangement.spacedBy(Spacing4),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.safety_notes_summary_count, totalItems),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val tierLabel = safetyTierLabel(highestTier)
                    if (tierLabel.isNotEmpty()) {
                        val (bg, fg) = safetyTierColors(highestTier)
                        SafetyPill(
                            text = tierLabel,
                            containerColor = bg,
                            contentColor = fg,
                            modifier = Modifier.testTag("safety_header_tier_badge")
                        )
                    }
                }
                if (collapsible) {
                    Spacer(modifier = Modifier.width(Spacing8))
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = stringResource(
                            if (expanded) R.string.safety_collapse_content_desc else R.string.safety_expand_content_desc
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.rotate(if (expanded) 180f else 0f)
                    )
                }
            }

            AnimatedVisibility(visible = !collapsible || expanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing12),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = Spacing16, end = Spacing16, bottom = Spacing16)
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        thickness = DividerThickness
                    )

                    if (triggeredNutrients.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.safety_section_nutrients),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        triggeredNutrients.forEachIndexed { index, note ->
                            if (index > 0) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    thickness = DividerThickness
                                )
                            }
                            TriggeredNutrientBlock(
                                note = note,
                                adviceCodes = adviceCodes,
                                uriHandler = uriHandler,
                                context = context
                            )
                        }
                    }

                    if (triggeredIngredients.isNotEmpty()) {
                        if (triggeredNutrients.isNotEmpty()) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                thickness = DividerThickness
                            )
                        }
                        Text(
                            text = stringResource(R.string.safety_section_ingredients),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        triggeredIngredients.forEachIndexed { index, ingredient ->
                            if (index > 0) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    thickness = DividerThickness
                                )
                            }
                            TriggeredIngredientBlock(
                                note = ingredient,
                                adviceCodes = adviceCodes,
                                foodNamesById = foodNamesById,
                                uriHandler = uriHandler,
                                context = context
                            )
                        }
                    }

                    if (showWatchSigns && !watchSigns.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(Spacing8),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("safety_watch_signs_box")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(Spacing6),
                                modifier = Modifier.padding(Spacing12)
                            ) {
                                Text(
                                    text = stringResource(R.string.safety_watch_signs_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = watchSigns,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                if (watchSignsSources.isNotEmpty()) {
                                    SafetySourcesRow(
                                        sources = watchSignsSources,
                                        linkColor = MaterialTheme.colorScheme.onErrorContainer,
                                        uriHandler = uriHandler,
                                        context = context
                                    )
                                }
                            }
                        }
                    }

                    if (disclaimer.isNotBlank()) {
                        Text(
                            text = disclaimer,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("safety_disclaimer_text")
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TriggeredNutrientBlock(
    note: SafetyNotesEngine.TriggeredNutrientNote,
    adviceCodes: Map<SafetyAdviceCode, String>,
    uriHandler: UriHandler,
    context: Context
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing6),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("safety_nutrient_item_${note.entry.id}")
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing8),
            verticalArrangement = Arrangement.spacedBy(Spacing4),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = note.entry.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            val tierLabel = safetyTierLabel(note.effectiveTier)
            if (tierLabel.isNotEmpty()) {
                val (bg, fg) = safetyTierColors(note.effectiveTier)
                SafetyPill(text = tierLabel, containerColor = bg, contentColor = fg)
            }
        }

        // Scopes and Organs pills
        val showScopeOrOrgan = note.scopes.isNotEmpty() || note.entry.organs.isNotEmpty()
        if (showScopeOrOrgan) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing6),
                verticalArrangement = Arrangement.spacedBy(Spacing4),
                modifier = Modifier.fillMaxWidth()
            ) {
                note.scopes.forEach { scope ->
                    val scopeLabel = when (scope) {
                        SafetyNotesEngine.SafetyTriggerScope.SINGLE_SERVING ->
                            stringResource(R.string.safety_scope_single_serving)
                        SafetyNotesEngine.SafetyTriggerScope.MEAL -> {
                            val mealName = note.peakMealType?.let { stringResource(it.labelRes) } ?: ""
                            if (mealName.isNotEmpty()) {
                                stringResource(R.string.safety_scope_meal, mealName)
                            } else null
                        }
                        SafetyNotesEngine.SafetyTriggerScope.DAY_TOTAL ->
                            stringResource(R.string.safety_scope_day_total)
                        SafetyNotesEngine.SafetyTriggerScope.INGREDIENT_TAG ->
                            stringResource(R.string.safety_scope_ingredient)
                        SafetyNotesEngine.SafetyTriggerScope.INFO -> null
                    }
                    if (scopeLabel != null) {
                        SafetyPill(
                            text = scopeLabel,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                note.entry.organs.forEach { organ ->
                    SafetyPill(
                        text = safetyOrganLabel(organ),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        val percentVal = note.dayTotalPercent ?: note.singleServingMaxPercent
        if (percentVal != null && percentVal.isFinite()) {
            val percentStr = PinnedLocaleFormatters.formatInteger(percentVal.roundToInt())
            val limit = note.officialLimit
            val limitUnit = note.officialLimitUnit
            val percentText = if (limit != null && limit.isFinite() && !limitUnit.isNullOrBlank()) {
                val limitStr = if (limit >= 10.0 && limit % 1.0 == 0.0) {
                    PinnedLocaleFormatters.formatInteger(limit.roundToInt())
                } else {
                    PinnedLocaleFormatters.formatDecimal(limit, 1, trimTrailingZero = true)
                }
                stringResource(R.string.safety_percent_of_limit_with_amount, percentStr, limitStr, limitUnit)
            } else {
                stringResource(R.string.safety_percent_of_limit, percentStr)
            }
            Text(
                text = percentText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (note.entry.summary.isNotBlank()) {
            Text(
                text = note.entry.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        note.entry.advice.forEach { advice ->
            val codeTitle = adviceCodes[advice.code]
            val line = if (!codeTitle.isNullOrBlank()) {
                "\u2022 $codeTitle: ${advice.text}"
            } else {
                "\u2022 ${advice.text}"
            }
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val conditionText = note.activeConditionNote
        if (!conditionText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(Spacing6),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("safety_condition_note_${note.entry.id}")
            ) {
                Column(modifier = Modifier.padding(Spacing8)) {
                    Text(
                        text = stringResource(R.string.safety_condition_note_label),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = conditionText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        if (note.entry.sources.isNotEmpty()) {
            SafetySourcesRow(
                sources = note.entry.sources,
                linkColor = MaterialTheme.colorScheme.primary,
                uriHandler = uriHandler,
                context = context
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TriggeredIngredientBlock(
    note: SafetyNotesEngine.TriggeredIngredientNote,
    adviceCodes: Map<SafetyAdviceCode, String>,
    foodNamesById: Map<String, String>,
    uriHandler: UriHandler,
    context: Context
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing6),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("safety_ingredient_item_${note.entry.id}")
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing8),
            verticalArrangement = Arrangement.spacedBy(Spacing4),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = note.entry.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            val tierLabel = safetyTierLabel(note.effectiveTier)
            if (tierLabel.isNotEmpty()) {
                val (bg, fg) = safetyTierColors(note.effectiveTier)
                SafetyPill(text = tierLabel, containerColor = bg, contentColor = fg)
            }
            val evidenceBadge = safetyEvidenceBadgeLabel(note.entry.evidence)
            if (evidenceBadge != null) {
                SafetyPill(
                    text = evidenceBadge,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (note.entry.organs.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing6),
                verticalArrangement = Arrangement.spacedBy(Spacing4),
                modifier = Modifier.fillMaxWidth()
            ) {
                note.entry.organs.forEach { organ ->
                    SafetyPill(
                        text = safetyOrganLabel(organ),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        if (foodNamesById.isNotEmpty()) {
            val matchedNames = note.matchingFoodIds.mapNotNull { foodNamesById[it] }.distinct()
            if (matchedNames.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.safety_flagged_foods_format, matchedNames.joinToString(", ")),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (note.entry.summary.isNotBlank()) {
            Text(
                text = note.entry.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        note.entry.advice.forEach { advice ->
            val codeTitle = adviceCodes[advice.code]
            val line = if (!codeTitle.isNullOrBlank()) {
                "\u2022 $codeTitle: ${advice.text}"
            } else {
                "\u2022 ${advice.text}"
            }
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val conditionText = note.activeConditionNote
        if (!conditionText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(Spacing6),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("safety_condition_note_${note.entry.id}")
            ) {
                Column(modifier = Modifier.padding(Spacing8)) {
                    Text(
                        text = stringResource(R.string.safety_condition_note_label),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = conditionText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        if (note.entry.sources.isNotEmpty()) {
            SafetySourcesRow(
                sources = note.entry.sources,
                linkColor = MaterialTheme.colorScheme.primary,
                uriHandler = uriHandler,
                context = context
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SafetySourcesRow(
    sources: List<SafetySource>,
    linkColor: Color,
    uriHandler: UriHandler,
    context: Context
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing4),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.safety_sources_title),
            style = MaterialTheme.typography.labelSmall,
            color = linkColor.copy(alpha = 0.85f)
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing12),
            verticalArrangement = Arrangement.spacedBy(Spacing4),
            modifier = Modifier.fillMaxWidth()
        ) {
            sources.forEach { source ->
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = MinTouchTarget)
                        .clickable(role = Role.Button) {
                            openSafetyUrlSafely(uriHandler, context, source.url)
                        }
                        .padding(vertical = Spacing4)
                        .testTag("safety_source_link_${source.title}")
                ) {
                    Text(
                        text = source.title,
                        style = MaterialTheme.typography.bodySmall.copy(
                            textDecoration = TextDecoration.Underline
                        ),
                        color = linkColor
                    )
                }
            }
        }
    }
}

@Composable
fun SupplementIngredientPickerSection(
    allIngredients: List<SafetyIngredientEntry>,
    filteredIngredients: List<SafetyIngredientEntry>,
    selectedTagIds: Set<String>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onToggleIngredient: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (allIngredients.isEmpty()) return

    Surface(
        shape = leafPick(RoundedCornerShape(Spacing8)) { leafCardShape() },
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("safety_contains_picker")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing8),
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing12)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.safety_contains_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.safety_contains_selected_count, selectedTagIds.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("safety_contains_selected_count")
                )
            }

            Text(
                text = stringResource(R.string.safety_contains_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(stringResource(R.string.safety_contains_search_placeholder)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.testTag("safety_contains_search_clear")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = stringResource(R.string.action_clear_filter)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("safety_contains_search_input")
            )

            if (filteredIngredients.isEmpty()) {
                Text(
                    text = stringResource(R.string.safety_contains_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(vertical = Spacing4)
                        .testTag("safety_contains_empty_text")
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing4),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    filteredIngredients.forEach { ingredient ->
                        val isChecked = ingredient.id in selectedTagIds
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MinTouchTarget)
                                .clickable(role = Role.Checkbox) {
                                    onToggleIngredient(ingredient.id)
                                }
                                .padding(horizontal = Spacing4, vertical = Spacing4)
                                .testTag("safety_ingredient_option_${ingredient.id}")
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = null
                            )
                            Spacer(modifier = Modifier.width(Spacing8))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ingredient.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (ingredient.aliases.isNotEmpty()) {
                                    Text(
                                        text = ingredient.aliases.joinToString(", "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            val evidenceBadge = safetyEvidenceBadgeLabel(ingredient.evidence)
                            if (evidenceBadge != null) {
                                Spacer(modifier = Modifier.width(Spacing8))
                                SafetyPill(
                                    text = evidenceBadge,
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
