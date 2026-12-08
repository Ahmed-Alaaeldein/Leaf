package com.example.savedmeals.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.di.AppViewModelProvider
import com.example.diary.ui.DiaryEntryUiItem
import com.example.savedmeals.domain.SavedMealItemDraft
import com.example.savedmeals.domain.SavedMealRules
import com.example.ui.theme.*

@Composable
fun SaveMealDialog(
    entries: List<DiaryEntryUiItem>,
    onDismiss: () -> Unit,
    onSaved: (savedName: String) -> Unit,
    viewModel: SavedMealsViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val errorResId by viewModel.saveErrorResId.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    var mealName by remember { mutableStateOf("") }

    val tooManyItems = entries.size > SavedMealRules.MAX_ITEMS_PER_MEAL

    LaunchedEffect(Unit) {
        viewModel.clearSaveError()
    }

    val effectiveErrorResId = if (tooManyItems) {
        R.string.error_saved_meal_too_many_items
    } else {
        errorResId
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = leafPick(AlertDialogDefaults.shape) { leafDialogShape() },
        containerColor = leafPick(AlertDialogDefaults.containerColor) { leafDialogContainerColor() },
        modifier = Modifier.testTag("save_meal_dialog"),
        title = {
            Text(
                text = stringResource(R.string.dialog_save_meal_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = mealName,
                    onValueChange = { updated ->
                        mealName = updated
                        if (errorResId != null) {
                            viewModel.clearSaveError()
                        }
                    },
                    label = {
                        Text(text = stringResource(R.string.label_saved_meal_name))
                    },
                    isError = effectiveErrorResId != null,
                    enabled = !tooManyItems && !isSaving,
                    singleLine = true,
                    shape = leafPick(OutlinedTextFieldDefaults.shape) { leafTextFieldShape() },
                    colors = leafPick(OutlinedTextFieldDefaults.colors()) { leafTextFieldColors() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_meal_name_input")
                )
                if (effectiveErrorResId != null) {
                    Spacer(modifier = Modifier.height(Spacing8))
                    Text(
                        text = stringResource(effectiveErrorResId),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("save_meal_error_text")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val drafts = entries.map { entry ->
                        SavedMealItemDraft(
                            foodId = entry.foodId,
                            foodName = entry.foodName,
                            servingAmount = entry.servingAmount,
                            servingLabel = entry.servingLabel,
                            grams = entry.grams
                        )
                    }
                    viewModel.submitSaveMeal(
                        rawName = mealName,
                        items = drafts,
                        onSuccess = onSaved
                    )
                },
                enabled = !tooManyItems && !isSaving,
                shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                modifier = Modifier.testTag("save_meal_confirm_button")
            ) {
                Text(text = stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving,
                modifier = Modifier.testTag("save_meal_cancel_button")
            ) {
                Text(text = stringResource(R.string.action_cancel))
            }
        }
    )
}
