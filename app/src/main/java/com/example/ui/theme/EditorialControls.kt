package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

internal inline fun <T> resolveLeafPick(isEditorial: Boolean, classic: T, editorial: () -> T): T =
    if (isEditorial) editorial() else classic

@Composable
inline fun <T> leafPick(classic: T, editorial: @Composable () -> T): T =
    if (LocalLeafTokens.current.isEditorial) editorial() else classic

@Composable fun leafButtonShape(): Shape = MaterialTheme.shapes.small
@Composable fun leafChipShape(): Shape = LocalLeafTokens.current.pillShape
@Composable fun leafTextFieldShape(): Shape = MaterialTheme.shapes.small
@Composable fun leafProgressTrackColor(): Color = MaterialTheme.colorScheme.surfaceContainerHigh
@Composable fun leafProgressShape(): Shape = MaterialTheme.shapes.extraSmall
@Composable fun leafDialogShape(): Shape = MaterialTheme.shapes.medium
@Composable fun leafDialogContainerColor(): Color = MaterialTheme.colorScheme.surfaceContainerLowest
@Composable fun leafSurfaceChipColor(): Color = MaterialTheme.colorScheme.surfaceContainerLowest

@Composable fun leafPrimaryButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary
)
@Composable fun leafSecondaryButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary
)
@Composable fun leafOutlinedButtonColors(): ButtonColors = ButtonDefaults.outlinedButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest, contentColor = MaterialTheme.colorScheme.primary
)
@Composable fun leafOutlinedButtonBorder(): BorderStroke =
    BorderStroke(LocalLeafTokens.current.cardBorderWidth, MaterialTheme.colorScheme.outlineVariant)

@Composable fun leafFilterChipColors(): SelectableChipColors = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest, labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)
@Composable fun leafFilterChipBorder(selected: Boolean, enabled: Boolean = true): BorderStroke =
    FilterChipDefaults.filterChipBorder(
        enabled = enabled, selected = selected, borderColor = MaterialTheme.colorScheme.outlineVariant,
        selectedBorderColor = MaterialTheme.colorScheme.primary, borderWidth = LocalLeafTokens.current.cardBorderWidth
    )

@Composable fun leafTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun leafTopBarColors(): TopAppBarColors =
    TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)

@Composable
fun Modifier.leafTopBarBorder(): Modifier {
    val tokens = LocalLeafTokens.current
    if (!tokens.isEditorial) return this
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    return drawBehind {
        val stroke = tokens.cardBorderWidth.toPx()
        val y = size.height - stroke / 2f
        drawLine(color = borderColor, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = stroke)
    }
}

@Composable
fun LeafNavIconBox(content: @Composable () -> Unit) {
    val tokens = LocalLeafTokens.current
    if (!tokens.isEditorial) { content(); return }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(tokens.compactIconButtonSize)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.small)
            .border(tokens.cardBorderWidth, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
    ) { content() }
}

@Composable
fun LeafSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    if (!LocalLeafTokens.current.isEditorial) {
        SnackbarHost(hostState = hostState, modifier = modifier)
    } else {
        SnackbarHost(hostState = hostState, modifier = modifier) { data ->
            Snackbar(
                snackbarData = data,
                shape = MaterialTheme.shapes.small,
                containerColor = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                actionColor = MaterialTheme.colorScheme.inversePrimary
            )
        }
    }
}
