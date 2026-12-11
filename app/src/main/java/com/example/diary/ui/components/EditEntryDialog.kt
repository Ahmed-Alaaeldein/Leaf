package com.example.diary.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.example.R
import com.example.diary.ui.DiaryEntryUiItem
import com.example.foods.domain.ServingCalculator
import com.example.ui.theme.*
import com.example.util.FoodLabelDisplay
import com.example.util.NumberInputNormalizer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditEntryDialog(
    entry: DiaryEntryUiItem,
    onDismiss: () -> Unit,
    onSaveAmount: (Double) -> Unit,
    onDelete: () -> Unit
) {
    var amountInput by remember { mutableStateOf(entry.servingAmount.toString()) }
    val parsedAmount = NumberInputNormalizer.parseDoubleOrNull(amountInput)
    val isValid = ServingCalculator.isValidAmount(parsedAmount)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = leafPick(CardShape) { leafDialogShape() },
        containerColor = leafPick(MaterialTheme.colorScheme.surface) { leafDialogContainerColor() },
        title = {
            Text(
                text = stringResource(R.string.title_edit_entry),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = entry.foodName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(Spacing12))

                Text(
                    text = stringResource(
                        R.string.label_amount_with_unit,
                        FoodLabelDisplay.portion(entry.servingLabel)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(Spacing8))

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    singleLine = true,
                    isError = !isValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = leafPick(CardShape) { leafTextFieldShape() },
                    colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_entry_amount_input")
                )

                if (!isValid) {
                    Spacer(modifier = Modifier.height(Spacing4))
                    Text(
                        text = stringResource(R.string.error_invalid_amount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isValid && parsedAmount != null) {
                        onSaveAmount(parsedAmount)
                    }
                },
                enabled = isValid,
                shape = leafPick(CardShape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                modifier = Modifier.testTag("dialog_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing8),
                verticalArrangement = Arrangement.spacedBy(Spacing4)
            ) {
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("dialog_delete_button")
                ) {
                    Text(stringResource(R.string.action_delete_entry))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dialog_cancel_button")
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    )
}
