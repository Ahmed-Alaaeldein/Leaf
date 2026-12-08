package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import com.example.R
import com.example.settings.data.WorkoutsTabMode
import com.example.ui.navigation.Screen
import com.example.ui.theme.*

private val RAIL_WIDTH = 80.dp

private val RailDestinations = listOf(
    Screen.Diary,
    Screen.Foods,
    Screen.Workouts,
    Screen.Progress
)

@Composable
fun MainNavigationRail(
    navController: NavController,
    currentDestination: NavDestination?,
    navBackStackEntry: NavBackStackEntry?,
    workoutsTabModeProvider: () -> WorkoutsTabMode,
    onQuickAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val leafTokens = LocalLeafTokens.current
    val isEditorial = leafTokens.isEditorial
    val endBorderColor = MaterialTheme.colorScheme.outlineVariant
    Surface(
        color = leafPick(MaterialTheme.colorScheme.surface) { MaterialTheme.colorScheme.surfaceContainerLowest },
        tonalElevation = leafPick(NavigationBarElevation) { Spacing0 },
        modifier = modifier
            .fillMaxHeight()
            .let { base ->
                if (!isEditorial) base else base.drawWithContent {
                    drawContent()
                    val strokePx = leafTokens.cardBorderWidth.toPx()
                    val x = size.width - strokePx / 2f
                    drawLine(color = endBorderColor, start = Offset(x, 0f), end = Offset(x, size.height), strokeWidth = strokePx)
                }
            }
            .testTag("landscape_navigation_rail")
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Vertical + WindowInsetsSides.Start
                    )
                )
        ) {
            SubcomposeLayout(modifier = Modifier.fillMaxHeight()) { constraints ->
                val railWidthPx = RAIL_WIDTH.roundToPx()
                val labelTextBudgetPx = (railWidthPx - 8.dp.roundToPx()).coerceAtLeast(0)

                val maxLabelWidthPx = subcompose("label_widths") {
                    RailDestinations.forEach { screen ->
                        Text(
                            text = stringResource(screen.tabLabelResId),
                            style = MaterialTheme.typography.labelSmall,
                            softWrap = false,
                            maxLines = 1,
                            modifier = Modifier.clearAndSetSemantics {}
                        )
                    }
                }.maxOfOrNull { it.measure(Constraints()).width } ?: 0

                val probeLabeledHeightPx = subcompose("probe_labeled") {
                    MainNavigationRailColumn(
                        showLabels = true,
                        applySemanticsAndTags = false,
                        navController = navController,
                        currentDestination = currentDestination,
                        navBackStackEntry = navBackStackEntry,
                        workoutsTabModeProvider = workoutsTabModeProvider,
                        onQuickAddClick = onQuickAddClick
                    )
                }.maxOfOrNull {
                    it.measure(
                        Constraints(
                            minWidth = railWidthPx,
                            maxWidth = railWidthPx,
                            minHeight = 0,
                            maxHeight = Constraints.Infinity
                        )
                    ).height
                } ?: 0

                val fitsVertically = !constraints.hasBoundedHeight ||
                    probeLabeledHeightPx <= constraints.maxHeight
                val fitsHorizontally = maxLabelWidthPx <= labelTextBudgetPx
                val showLabels = fitsVertically && fitsHorizontally

                val activePlaceables = subcompose("active_rail") {
                    MainNavigationRailColumn(
                        showLabels = showLabels,
                        applySemanticsAndTags = true,
                        navController = navController,
                        currentDestination = currentDestination,
                        navBackStackEntry = navBackStackEntry,
                        workoutsTabModeProvider = workoutsTabModeProvider,
                        onQuickAddClick = onQuickAddClick
                    )
                }.map {
                    it.measure(
                        constraints.copy(
                            minWidth = railWidthPx,
                            maxWidth = railWidthPx,
                            minHeight = 0
                        )
                    )
                }

                val layoutHeight = if (constraints.hasBoundedHeight) {
                    constraints.maxHeight
                } else {
                    activePlaceables.maxOfOrNull { it.height } ?: 0
                }

                layout(railWidthPx, layoutHeight) {
                    activePlaceables.forEach { it.placeRelative(0, 0) }
                }
            }
        }
    }
}

@Composable
private fun MainNavigationRailColumn(
    showLabels: Boolean,
    applySemanticsAndTags: Boolean,
    navController: NavController,
    currentDestination: NavDestination?,
    navBackStackEntry: NavBackStackEntry?,
    workoutsTabModeProvider: () -> WorkoutsTabMode,
    onQuickAddClick: () -> Unit
) {
    val containerModifier = Modifier
        .width(RAIL_WIDTH)
        .padding(vertical = Spacing8, horizontal = Spacing4)
        .let { base -> if (applySemanticsAndTags) base else base.clearAndSetSemantics {} }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (showLabels) Spacing4 else Spacing4),
        modifier = containerModifier
    ) {
        val fabSize = if (showLabels) Spacing56 else Spacing48
        val fabContentDesc = stringResource(R.string.action_quick_add)
        FloatingActionButton(
            onClick = onQuickAddClick,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = Spacing4,
                pressedElevation = Spacing4
            ),
            modifier = Modifier
                .size(fabSize)
                .then(if (applySemanticsAndTags) Modifier.testTag("rail_add_button") else Modifier)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = if (applySemanticsAndTags) fabContentDesc else null
            )
        }

        Spacer(modifier = Modifier.height(Spacing4))

        val leafTokens = LocalLeafTokens.current
        val isEditorial = leafTokens.isEditorial
        val primaryColor = MaterialTheme.colorScheme.primary
        RailDestinations.forEach { screen ->
            val selected = isNavDestinationSelected(screen, currentDestination, navBackStackEntry)
            val labelText = stringResource(screen.tabLabelResId)
            val itemModifier = Modifier
                .fillMaxWidth()
                .let { mod ->
                    if (showLabels) mod.heightIn(min = MinTouchTarget) else mod.height(MinTouchTarget)
                }
                .let { mod ->
                    if (isEditorial && selected) {
                        mod.drawWithContent {
                            drawContent()
                            val insetPx = leafTokens.spaceSm.toPx()
                            val strokePx = Spacing2.toPx()
                            val endY = (size.height - insetPx).coerceAtLeast(insetPx)
                            drawLine(
                                color = primaryColor,
                                start = Offset(strokePx / 2f, insetPx),
                                end = Offset(strokePx / 2f, endY),
                                strokeWidth = strokePx
                            )
                        }
                    } else mod
                }
                .then(
                    if (applySemanticsAndTags) {
                        Modifier
                            .testTag(screen.testTag)
                            .semantics {
                                if (!showLabels) {
                                    contentDescription = labelText
                                }
                            }
                    } else {
                        Modifier
                    }
                )

            NavigationRailItem(
                selected = selected,
                onClick = {
                    navigateOnBottomTabSelected(
                        navController = navController,
                        screen = screen,
                        selected = selected,
                        currentDestination = currentDestination,
                        navBackStackEntry = navBackStackEntry,
                        workoutsTabMode = workoutsTabModeProvider()
                    )
                },
                icon = {
                    Icon(
                        painter = painterResource(screen.iconResId),
                        contentDescription = if (applySemanticsAndTags && showLabels) labelText else null
                    )
                },
                label = if (showLabels) {
                    {
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    null
                },
                alwaysShowLabel = showLabels,
                colors = if (isEditorial) {
                    NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = Color.Transparent,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                modifier = itemModifier
            )
        }
    }
}
