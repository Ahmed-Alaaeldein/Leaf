package com.example.targets.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.targets.domain.NutrientCatalogItem
import com.example.ui.theme.*
import com.example.util.NutrientDisplayNames

@Composable
fun HighlightedNutrientsDialog(
    catalog: List<NutrientCatalogItem>,
    selectedKeys: List<String>,
    onToggleKey: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val resources = LocalContext.current.resources
    val configuration = LocalConfiguration.current
    val filteredCatalog = remember(searchQuery, catalog, configuration) {
        if (searchQuery.isBlank()) {
            catalog
        } else {
            catalog.filter { item ->
                NutrientDisplayNames.matchesSearch(
                    query = searchQuery,
                    nutrientKey = item.key,
                    englishName = item.name,
                    englishGroup = item.group,
                    resources = resources
                )
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = leafPick(AlertDialogDefaults.shape) { leafDialogShape() },
        containerColor = leafPick(AlertDialogDefaults.containerColor) { leafDialogContainerColor() },
        title = {
            Column {
                Text(
                    text = stringResource(R.string.highlighted_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(Spacing4Dp))
                Text(
                    text = stringResource(R.string.highlighted_count_format, selectedKeys.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selectedKeys.size >= 8) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.highlighted_filter_placeholder)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear_search))
                            }
                        }
                    },
                    singleLine = true,
                    shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                    colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("highlighted_search_field")
                )

                if (selectedKeys.size >= 8) {
                    Spacer(modifier = Modifier.height(Spacing8))
                    Text(
                        text = stringResource(R.string.highlighted_limit_reached),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("highlighted_limit_notice")
                    )
                }

                Spacer(modifier = Modifier.height(Spacing12))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 350.dp)
                        .testTag("highlighted_nutrients_list")
                ) {
                    items(filteredCatalog, key = { it.key }) { item ->
                        val isSelected = selectedKeys.contains(item.key)
                        val canSelectMore = selectedKeys.size < 8

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = isSelected || canSelectMore) {
                                    onToggleKey(item.key)
                                }
                                .padding(vertical = 4.dp)
                                .testTag("highlighted_item_${item.key}")
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { onToggleKey(item.key) },
                                enabled = isSelected || canSelectMore
                            )
                            Spacer(modifier = Modifier.width(Spacing8))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = NutrientDisplayNames.nutrientName(item.key, item.name),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected || canSelectMore) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                )
                                Text(
                                    text = stringResource(
                                        R.string.format_bullet_pair,
                                        NutrientDisplayNames.groupName(item.group),
                                        item.unit
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("highlighted_dialog_done_button")
            ) {
                Text(stringResource(R.string.action_done))
            }
        },
        modifier = modifier.testTag("highlighted_nutrients_dialog")
    )
}

private val Spacing4Dp = 4.dp
