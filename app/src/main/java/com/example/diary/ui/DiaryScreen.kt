package com.example.diary.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.diary.domain.formatBreakdownPortion
import com.example.diary.domain.formatServingQuantity
import com.example.diary.domain.isOneServingLabel
import com.example.util.FoodLabelDisplay
import com.example.diary.domain.pluralQuantityForServing
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.diary.data.MealType
import com.example.diary.domain.CopyDayRequest
import com.example.diary.domain.CopyMealRequest
import com.example.diary.ui.components.CalorieRingCanvas
import com.example.diary.ui.components.EditEntryDialog
import com.example.energy.domain.DiaryEnergyStatus
import com.example.energy.domain.DiaryEnergyUi
import com.example.foods.data.ImportState
import com.example.foods.domain.ServingCalculator
import com.example.hydration.domain.HydrationState
import com.example.hydration.ui.AddWaterAmountDialog
import com.example.hydration.ui.HydrationDetailSheet
import com.example.hydration.ui.HydrationDiaryCard
import com.example.hydration.ui.HydrationFormatting
import com.example.safety.ui.SafetyDiaryEntryChip
import com.example.settings.data.HydrationVolumeUnit
import com.example.settings.data.TrackerEnergyMode
import com.example.ui.theme.CardBorderWidth
import com.example.ui.theme.CardStackBreakpoint
import com.example.ui.theme.DividerThickness
import com.example.ui.theme.LocalLeafTokens
import com.example.ui.theme.LocalMacroColors
import com.example.ui.theme.MacroBarHeight
import com.example.ui.theme.MacroColorDotSize
import com.example.ui.theme.MacroProgressBarHeight
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.ScreenMaxWidth
import com.example.ui.theme.Spacing12
import com.example.ui.theme.Spacing16
import com.example.ui.theme.Spacing24
import com.example.ui.theme.Spacing32
import com.example.ui.theme.Spacing4
import com.example.ui.theme.Spacing8
import com.example.ui.theme.LeafSnackbarHost
import com.example.ui.theme.leafCardBorder
import com.example.ui.theme.leafCardColors
import com.example.ui.theme.leafCardShape
import com.example.ui.theme.leafDialogContainerColor
import com.example.ui.theme.leafDialogShape
import com.example.ui.theme.leafButtonShape
import com.example.ui.theme.leafPick
import com.example.ui.theme.leafPrimaryButtonColors
import androidx.compose.runtime.rememberCoroutineScope
import com.example.savedmeals.ui.SaveMealDialog
import com.example.savedmeals.ui.SavedMealsBottomSheet
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiaryScreen(
    viewModel: DiaryViewModel,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onNavigateToWeightLog: () -> Unit = {},
    onNavigateToDayReport: (Long) -> Unit = {},
    onNavigateToFoodDetail: (String) -> Unit = {},
    onAddFoodToMeal: (MealType, Long) -> Unit = { _, _ -> },
    snackbarHostState: SnackbarHostState? = null,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()
    val hydrationState by viewModel.hydrationState.collectAsStateWithLifecycle()
    val hydrationEntries by viewModel.hydrationEntries.collectAsStateWithLifecycle()
    val leafTokens = LocalLeafTokens.current
    val isEditorial = leafTokens.isEditorial
    val context = LocalContext.current
    var editingEntry by remember { mutableStateOf<DiaryEntryUiItem?>(null) }
    var showDayMenu by remember { mutableStateOf(false) }
    var expandedMealMenu by remember { mutableStateOf<MealType?>(null) }
    var copyMealTarget by remember { mutableStateOf<MealType?>(null) }
    var showCopyDayDialog by remember { mutableStateOf(false) }
    var saveMealTarget by remember { mutableStateOf<MealType?>(null) }
    var addSavedMealTarget by remember { mutableStateOf<MealType?>(null) }
    var showCustomWaterDialog by remember { mutableStateOf(false) }
    var showWaterDetailSheet by remember { mutableStateOf(false) }

    val activeHydrationUnit by rememberUpdatedState(
        (hydrationState as? HydrationState.Enabled)?.unit ?: HydrationVolumeUnit.ML
    )

    val coroutineScope = rememberCoroutineScope()
    val fallbackSnackbarHostState = remember { SnackbarHostState() }
    val activeSnackbarHostState = snackbarHostState ?: fallbackSnackbarHostState

    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is DiaryUiEvent.ShowMessage -> {
                    Toast.makeText(context, context.getString(event.messageResId), Toast.LENGTH_SHORT).show()
                }
                is DiaryUiEvent.ShowCopyResult -> {
                    val message = if (event.source == CopySource.SAVED_MEAL) {
                        when {
                            event.copiedCount == 0 && event.skippedCount > 0 -> {
                                if (event.skippedCount == 1) {
                                    context.getString(R.string.saved_meal_added_skipped_all_single)
                                } else {
                                    context.getString(R.string.saved_meal_added_skipped_all, event.skippedCount)
                                }
                            }
                            event.copiedCount > 0 && event.skippedCount == 0 -> {
                                if (event.copiedCount == 1) {
                                    context.getString(R.string.saved_meal_added_success_single)
                                } else {
                                    context.getString(R.string.saved_meal_added_success, event.copiedCount)
                                }
                            }
                            event.copiedCount == 1 -> {
                                context.getString(R.string.saved_meal_added_with_skips_single_add, event.skippedCount)
                            }
                            else -> {
                                context.getString(R.string.saved_meal_added_with_skips, event.copiedCount, event.skippedCount)
                            }
                        }
                    } else {
                        when {
                            event.copiedCount == 0 && event.skippedCount > 0 -> {
                                if (event.skippedCount == 1) {
                                    context.getString(R.string.copy_snackbar_skipped_all_single)
                                } else {
                                    context.getString(R.string.copy_snackbar_skipped_all, event.skippedCount)
                                }
                            }
                            event.copiedCount > 0 && event.skippedCount == 0 -> {
                                if (event.copiedCount == 1) {
                                    context.getString(R.string.copy_snackbar_success_single)
                                } else {
                                    context.getString(R.string.copy_snackbar_success, event.copiedCount)
                                }
                            }
                            event.copiedCount == 1 && event.skippedCount == 1 -> {
                                context.getString(R.string.copy_snackbar_with_skips_single_both)
                            }
                            event.copiedCount == 1 -> {
                                context.getString(R.string.copy_snackbar_with_skips_single_copy, event.skippedCount)
                            }
                            event.skippedCount == 1 -> {
                                context.getString(R.string.copy_snackbar_with_skips_single_skip, event.copiedCount)
                            }
                            else -> {
                                context.getString(R.string.copy_snackbar_with_skips, event.copiedCount, event.skippedCount)
                            }
                        }
                    }
                    val actionLabel = if (event.canUndo) context.getString(R.string.action_undo) else null
                    activeSnackbarHostState.currentSnackbarData?.dismiss()
                    val result = activeSnackbarHostState.showSnackbar(
                        message = message,
                        actionLabel = actionLabel,
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoCopy()
                    }
                }
                is DiaryUiEvent.ShowWaterAdded -> {
                    val unit = activeHydrationUnit
                    val unitLabel = context.getString(HydrationFormatting.unitLabelRes(unit))
                    val formattedAmount = HydrationFormatting.formatVolume(
                        ml = event.amountMl,
                        unit = unit,
                        unitLabel = unitLabel
                    )
                    val message = context.getString(R.string.hydration_added_format, formattedAmount)
                    val undoLabel = context.getString(R.string.hydration_undo)
                    activeSnackbarHostState.currentSnackbarData?.dismiss()
                    val result = activeSnackbarHostState.showSnackbar(
                        message = message,
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoAddWater(event.entryId)
                    }
                }
            }
        }
    }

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

    editingEntry?.let { entry ->
        EditEntryDialog(
            entry = entry,
            onDismiss = { editingEntry = null },
            onSaveAmount = { newAmount ->
                viewModel.updateEntryAmount(entry.id, newAmount)
                editingEntry = null
            },
            onDelete = {
                viewModel.deleteEntry(entry.id)
                editingEntry = null
            }
        )
    }

    copyMealTarget?.let { sourceMeal ->
        val entryCount = uiState.meals.firstOrNull { it.mealType == sourceMeal }?.entries?.size ?: 0
        val sourceDate = LocalDate.ofEpochDay(uiState.epochDay)
        CopyMealDialog(
            sourceMeal = sourceMeal,
            sourceDate = sourceDate,
            entryCount = entryCount,
            today = viewModel.currentLocalDate(),
            onDismiss = { copyMealTarget = null },
            onConfirm = { destMeal, destDate ->
                viewModel.copyMeal(
                    CopyMealRequest(
                        sourceMeal = sourceMeal,
                        sourceDate = sourceDate,
                        destMeal = destMeal,
                        destDate = destDate
                    )
                )
                copyMealTarget = null
            }
        )
    }

    if (showCopyDayDialog) {
        val totalDayEntries = uiState.meals.sumOf { it.entries.size }
        val sourceDate = LocalDate.ofEpochDay(uiState.epochDay)
        CopyDayDialog(
            sourceDate = sourceDate,
            entryCount = totalDayEntries,
            today = viewModel.currentLocalDate(),
            onDismiss = { showCopyDayDialog = false },
            onConfirm = { destDate ->
                viewModel.copyDay(
                    CopyDayRequest(
                        sourceDate = sourceDate,
                        destDate = destDate
                    )
                )
                showCopyDayDialog = false
            }
        )
    }

    saveMealTarget?.let { sourceMeal ->
        val entries = uiState.meals.firstOrNull { it.mealType == sourceMeal }?.entries.orEmpty()
        SaveMealDialog(
            entries = entries,
            onDismiss = { saveMealTarget = null },
            onSaved = { savedName ->
                saveMealTarget = null
                coroutineScope.launch {
                    activeSnackbarHostState.currentSnackbarData?.dismiss()
                    activeSnackbarHostState.showSnackbar(
                        message = context.getString(R.string.msg_saved_meal_saved, savedName)
                    )
                }
            }
        )
    }

    addSavedMealTarget?.let { destMeal ->
        SavedMealsBottomSheet(
            onDismiss = { addSavedMealTarget = null },
            onSelectMeal = { items ->
                viewModel.addSavedMealEntries(destMeal, items)
                addSavedMealTarget = null
            }
        )
    }

    val enabledHydration = hydrationState as? HydrationState.Enabled
    if (showCustomWaterDialog && enabledHydration != null) {
        AddWaterAmountDialog(
            unit = enabledHydration.unit,
            onDismiss = { showCustomWaterDialog = false },
            onConfirmMl = { amountMl ->
                showCustomWaterDialog = false
                viewModel.logWater(amountMl)
            }
        )
    }

    if (showWaterDetailSheet && enabledHydration != null) {
        HydrationDetailSheet(
            state = enabledHydration,
            entries = hydrationEntries,
            onDeleteEntry = viewModel::deleteWaterEntry,
            onDismiss = { showWaterDetailSheet = false }
        )
    }

    uiState.migrationPromptTarget?.let { target ->
        val targetStr = target.roundToInt().toString()
        AlertDialog(
            onDismissRequest = { viewModel.onConfirmEnergyMigration(false) },
            shape = leafPick(androidx.compose.material3.AlertDialogDefaults.shape) { leafDialogShape() },
            containerColor = leafPick(androidx.compose.material3.AlertDialogDefaults.containerColor) { leafDialogContainerColor() },
            title = {
                Text(
                    text = stringResource(R.string.dialog_update_target_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = stringResource(R.string.dialog_update_target_message, targetStr),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.onConfirmEnergyMigration(true) },
                    shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                    colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                    modifier = Modifier.testTag("dialog_update_button")
                ) {
                    Text(text = stringResource(R.string.action_update))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.onConfirmEnergyMigration(false) },
                    modifier = Modifier.testTag("dialog_keep_current_button")
                ) {
                    Text(text = stringResource(R.string.action_keep_current))
                }
            }
        )
    }

    val currentImportState = importState
    if (currentImportState is ImportState.Importing) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = Spacing32)
            ) {
                val progress = currentImportState.progress
                if (progress != null) {
                    val percent = (progress * 100f).roundToInt()
                    LinearProgressIndicator(
                        progress = { progress },
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Spacing8)
                            .testTag("diary_import_progress_bar")
                    )
                    Spacer(modifier = Modifier.height(Spacing16))
                    Text(
                        text = stringResource(R.string.foods_preparing_database_progress, percent),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("diary_import_progress_text")
                    )
                } else {
                    LinearProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Spacing8)
                            .testTag("diary_import_progress_bar")
                    )
                    Spacer(modifier = Modifier.height(Spacing16))
                    Text(
                        text = stringResource(R.string.foods_preparing_database),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("diary_import_progress_text")
                    )
                }
            }
        }
        return
    }

    if (currentImportState is ImportState.Error) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(Spacing16)
            ) {
                Text(
                    text = stringResource(R.string.food_import_error),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("food_import_error_message")
                )
                Spacer(modifier = Modifier.height(Spacing16))
                Button(
                    onClick = viewModel::retryImport,
                    modifier = Modifier.testTag("retry_import_button")
                ) {
                    Text(text = stringResource(R.string.action_retry))
                }
            }
        }
        return
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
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
                // Row 1: Title, Tracker Chip (when ON), Diary Overflow & Settings Gear Button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("diary_title_header")
                ) {
                    Text(
                        text = stringResource(R.string.title_diary),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("diary_screen_title")
                    )

                    val headerEnergy = uiState.energy
                    if (headerEnergy != null && headerEnergy.status != DiaryEnergyStatus.OFF) {
                        val chipText = when (headerEnergy.status) {
                            DiaryEnergyStatus.OFF -> ""
                            DiaryEnergyStatus.ACTIVE -> stringResource(
                                R.string.format_kcal,
                                String.format(Locale.US, "%.0f", headerEnergy.trackerActiveKcal)
                            )
                            DiaryEnergyStatus.NO_PERMISSION -> stringResource(R.string.tracker_chip_no_permission)
                            DiaryEnergyStatus.NO_DATA -> stringResource(R.string.tracker_chip_no_data)
                            DiaryEnergyStatus.UNAVAILABLE -> stringResource(R.string.tracker_chip_unavailable)
                            DiaryEnergyStatus.ERROR -> stringResource(R.string.tracker_chip_error)
                        }
                        Spacer(modifier = Modifier.width(Spacing8))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .widthIn(max = 152.dp)
                                .testTag("diary_tracker_chip")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Spacing4),
                                modifier = Modifier.padding(horizontal = Spacing8, vertical = Spacing4)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_timer),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = chipText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val totalDayEntries = uiState.meals.sumOf { it.entries.size }
                        Box {
                            IconButton(
                                onClick = { showDayMenu = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(MinTouchTarget)
                                    .testTag("diary_overflow_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = stringResource(R.string.diary_actions_content_description),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            DropdownMenu(
                                expanded = showDayMenu,
                                onDismissRequest = { showDayMenu = false },
                                modifier = Modifier.testTag("diary_overflow_menu")
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(text = stringResource(R.string.action_copy_day))
                                            if (totalDayEntries == 0) {
                                                Text(
                                                    text = stringResource(R.string.copy_day_disabled_empty),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    },
                                    enabled = totalDayEntries > 0,
                                    onClick = {
                                        showDayMenu = false
                                        showCopyDayDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_item_copy_day")
                                )
                            }
                        }

                        IconButton(
                            onClick = onNavigateToSettings,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(MinTouchTarget)
                                .testTag("settings_button")
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings_gear),
                                contentDescription = stringResource(R.string.title_settings),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

            Spacer(modifier = Modifier.height(Spacing12))

            // Row 2: Date Navigation (Left arrow at left, date centered, right arrow at right)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("date_navigation_header")
            ) {
                DiaryDateStepButton(
                    onClick = viewModel::previousDay,
                    isNext = false,
                    contentDesc = stringResource(R.string.action_prev_day),
                    isEditorial = isEditorial,
                    testTag = "previous_day_button"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { viewModel.goToToday() }
                ) {
                    Text(
                        text = uiState.formattedDate,
                        style = if (isEditorial) {
                            MaterialTheme.typography.headlineMedium
                        } else {
                            MaterialTheme.typography.titleLarge
                        },
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (uiState.isToday) {
                        Text(
                            text = stringResource(R.string.label_today),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                DiaryDateStepButton(
                    onClick = viewModel::nextDay,
                    isNext = true,
                    contentDesc = stringResource(R.string.action_next_day),
                    isEditorial = isEditorial,
                    testTag = "next_day_button"
                )
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // Profile prompt card (when !profileSaved and not dismissed this session)
            if (uiState.showProfilePromptCard) {
                Card(
                    shape = leafCardShape(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    border = BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = Spacing16)
                        .testTag("profile_prompt_card")
                ) {
                    Column(modifier = Modifier.padding(Spacing16)) {
                        Text(
                            text = stringResource(R.string.diary_prompt_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(Spacing4))
                        Text(
                            text = stringResource(R.string.diary_prompt_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(Spacing12))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Spacing8),
                            verticalArrangement = Arrangement.spacedBy(Spacing4),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onNavigateToProfile,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .heightIn(min = MinTouchTarget)
                                    .testTag("enter_details_button")
                            ) {
                                Text(text = stringResource(R.string.action_enter_details))
                            }
                            androidx.compose.material3.OutlinedButton(
                                onClick = onNavigateToWeightLog,
                                modifier = Modifier
                                    .heightIn(min = MinTouchTarget)
                                    .testTag("diary_prompt_log_weight_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.diary_prompt_action_log_weight),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            TextButton(
                                onClick = viewModel::dismissProfilePromptThisSession,
                                modifier = Modifier
                                    .heightIn(min = MinTouchTarget)
                                    .testTag("not_now_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.action_not_now),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Daily Nutrition Summary Card (Click target for Day Report)
            Card(
                shape = leafCardShape(),
                colors = leafCardColors(),
                border = leafCardBorder(),
                elevation = CardDefaults.cardElevation(defaultElevation = leafTokens.cardElevation),
                modifier = Modifier
                    .fillMaxWidth()
                    .let { baseModifier ->
                        val openDayReportDesc = stringResource(R.string.action_open_day_report)
                        baseModifier
                            .clickable(
                                role = Role.Button,
                                onClickLabel = openDayReportDesc
                            ) {
                                onNavigateToDayReport(uiState.epochDay)
                            }
                            .semantics {
                                contentDescription = openDayReportDesc
                            }
                    }
                    .testTag("diary_summary_card")
            ) {
                Column(modifier = Modifier.padding(Spacing16)) {
                    BoxWithConstraints(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val fontScale = LocalDensity.current.fontScale
                        val effectiveBreakpoint = CardStackBreakpoint * maxOf(1f, fontScale)
                        // Note: maxWidth is the card's inner width (after screen padding 16dp and card padding 16dp each side).
                        if (maxWidth < effectiveBreakpoint) {
                            // Stacked layout for narrow widths / small screens
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                CalorieRingCanvas(
                                    consumedCalories = uiState.totalCalories,
                                    targetCalories = uiState.ringCalorieTarget,
                                    proteinG = uiState.totalProtein,
                                    carbsG = uiState.totalCarbs,
                                    fatG = uiState.totalFat,
                                    extraRoomKcal = uiState.ringExtraRoomKcal
                                )

                                if (uiState.energy != null && uiState.energy?.status != DiaryEnergyStatus.OFF) {
                                    Spacer(modifier = Modifier.height(Spacing8))
                                    DiaryEnergyLine(
                                        energy = uiState.energy,
                                        centered = true
                                    )
                                }

                                Spacer(modifier = Modifier.height(Spacing16))

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(Spacing12),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    MacroBlockItem(
                                        label = stringResource(R.string.label_protein),
                                        currentG = uiState.totalProtein,
                                        targetG = uiState.proteinTarget,
                                        color = LocalMacroColors.current.protein,
                                        testTag = "protein_progress"
                                    )
                                    MacroBlockItem(
                                        label = stringResource(R.string.label_carbs),
                                        currentG = uiState.totalCarbs,
                                        targetG = uiState.carbsTarget,
                                        color = LocalMacroColors.current.carbs,
                                        testTag = "carbs_progress"
                                    )
                                    MacroBlockItem(
                                        label = stringResource(R.string.label_fat),
                                        currentG = uiState.totalFat,
                                        targetG = uiState.fatTarget,
                                        color = LocalMacroColors.current.fat,
                                        testTag = "fat_progress"
                                    )
                                }
                            }
                        } else {
                            // Side-by-side layout: ring on left, macro blocks on right
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    CalorieRingCanvas(
                                        consumedCalories = uiState.totalCalories,
                                        targetCalories = uiState.ringCalorieTarget,
                                        proteinG = uiState.totalProtein,
                                        carbsG = uiState.totalCarbs,
                                        fatG = uiState.totalFat,
                                        extraRoomKcal = uiState.ringExtraRoomKcal
                                    )

                                    Spacer(modifier = Modifier.width(Spacing16))

                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(Spacing12),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        MacroBlockItem(
                                            label = stringResource(R.string.label_protein),
                                            currentG = uiState.totalProtein,
                                            targetG = uiState.proteinTarget,
                                            color = LocalMacroColors.current.protein,
                                            testTag = "protein_progress"
                                        )
                                        MacroBlockItem(
                                            label = stringResource(R.string.label_carbs),
                                            currentG = uiState.totalCarbs,
                                            targetG = uiState.carbsTarget,
                                            color = LocalMacroColors.current.carbs,
                                            testTag = "carbs_progress"
                                        )
                                        MacroBlockItem(
                                            label = stringResource(R.string.label_fat),
                                            currentG = uiState.totalFat,
                                            targetG = uiState.fatTarget,
                                            color = LocalMacroColors.current.fat,
                                            testTag = "fat_progress"
                                        )
                                    }
                                }

                                if (uiState.energy != null && uiState.energy?.status != DiaryEnergyStatus.OFF) {
                                    Spacer(modifier = Modifier.height(Spacing8))
                                    DiaryEnergyLine(
                                        energy = uiState.energy,
                                        centered = false
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(Spacing12))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(Spacing8))

                    // Trailing discoverable row for Day Report
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth().testTag("day_report_cta_row")
                    ) {
                        Text(
                            text = stringResource(R.string.action_full_day_report),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.rotate(-90f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing24))

            if (enabledHydration != null) {
                HydrationDiaryCard(
                    state = enabledHydration,
                    onQuickAdd = viewModel::logWater,
                    onOpenCustomDialog = { showCustomWaterDialog = true },
                    onOpenDetailSheet = { showWaterDetailSheet = true }
                )

                Spacer(modifier = Modifier.height(Spacing24))
            }

            // 4 Meal Sections (Breakfast, Lunch, Dinner, Snacks)
            uiState.meals.forEach { mealSection ->
                val mealTitle = stringResource(mealSection.mealType.labelRes)
                Card(
                    shape = leafCardShape(),
                    colors = leafCardColors(),
                    border = leafCardBorder(),
                    elevation = CardDefaults.cardElevation(defaultElevation = leafTokens.cardElevation),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = Spacing16)
                        .testTag("meal_section_${mealSection.mealType.name.lowercase()}")
                ) {
                    Column(modifier = Modifier.padding(Spacing16)) {
                        val mealHasEntries = mealSection.entries.isNotEmpty()
                        val mealTagSuffix = mealSection.mealType.name.lowercase()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mealTitle,
                                    style = if (isEditorial) {
                                        MaterialTheme.typography.headlineSmall
                                    } else {
                                        MaterialTheme.typography.titleMedium
                                    },
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (mealHasEntries) {
                                    Text(
                                        text = stringResource(
                                            R.string.format_meal_macros,
                                            String.format(Locale.US, "%.0f", mealSection.totalProteinG),
                                            String.format(Locale.US, "%.0f", mealSection.totalCarbsG),
                                            String.format(Locale.US, "%.0f", mealSection.totalFatG)
                                        ),
                                        style = if (isEditorial) {
                                            MaterialTheme.typography.bodySmall
                                        } else {
                                            MaterialTheme.typography.labelSmall
                                        },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("meal_macros_$mealTagSuffix")
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(Spacing8))
                            Text(
                                text = stringResource(R.string.format_meal_calories, String.format(Locale.US, "%.0f", mealSection.totalCaloriesKcal)),
                                style = if (isEditorial) leafTokens.monoMd else MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                            Box {
                                IconButton(
                                    onClick = { expandedMealMenu = mealSection.mealType },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(MinTouchTarget)
                                        .testTag("meal_actions_$mealTagSuffix")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = stringResource(R.string.meal_actions_content_description),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DropdownMenu(
                                    expanded = expandedMealMenu == mealSection.mealType,
                                    onDismissRequest = { expandedMealMenu = null },
                                    modifier = Modifier.testTag("meal_menu_$mealTagSuffix")
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(text = stringResource(R.string.action_copy_meal))
                                                if (!mealHasEntries) {
                                                    Text(
                                                        text = stringResource(R.string.copy_meal_disabled_empty),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        },
                                        enabled = mealHasEntries,
                                        onClick = {
                                            expandedMealMenu = null
                                            copyMealTarget = mealSection.mealType
                                        },
                                        modifier = Modifier.testTag("menu_item_copy_meal_$mealTagSuffix")
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(text = stringResource(R.string.action_save_as_meal))
                                                if (!mealHasEntries) {
                                                    Text(
                                                        text = stringResource(R.string.save_meal_disabled_empty),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        },
                                        enabled = mealHasEntries,
                                        onClick = {
                                            expandedMealMenu = null
                                            saveMealTarget = mealSection.mealType
                                        },
                                        modifier = Modifier.testTag("menu_item_save_meal_$mealTagSuffix")
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(text = stringResource(R.string.action_add_saved_meal))
                                        },
                                        onClick = {
                                            expandedMealMenu = null
                                            addSavedMealTarget = mealSection.mealType
                                        },
                                        modifier = Modifier.testTag("menu_item_add_saved_meal_$mealTagSuffix")
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(Spacing8))

                        if (mealSection.entries.isEmpty()) {
                            Text(
                                text = stringResource(R.string.empty_meal),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = Spacing8)
                            )
                        } else {
                            if (isEditorial) {
                                HorizontalDivider(
                                    thickness = DividerThickness,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            }
                            mealSection.entries.forEach { entry ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.onEntryClicked(entry) {
                                                editingEntry = entry
                                            }
                                        }
                                        .padding(vertical = Spacing8)
                                        .testTag("diary_entry_${entry.id}")
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.foodName,
                                            style = if (isEditorial) {
                                                MaterialTheme.typography.bodyMedium
                                            } else {
                                                MaterialTheme.typography.bodyLarge
                                            },
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val displayServingLabel = if (entry.isSupplement && isOneServingLabel(entry.servingLabel)) {
                                            entry.servingLabel
                                        } else {
                                            FoodLabelDisplay.portion(entry.servingLabel)
                                        }
                                        val servingSubtitle = formatBreakdownPortion(
                                            quantity = entry.servingAmount,
                                            label = displayServingLabel,
                                            grams = entry.grams,
                                            multiplierFormat = stringResource(R.string.day_report_breakdown_portion_multiplier),
                                            standardFormat = stringResource(R.string.day_report_breakdown_portion_standard),
                                            isSupplement = entry.isSupplement,
                                            multiplierNoGramsFormat = stringResource(R.string.format_serving_multiplier_no_grams),
                                            standardNoGramsFormat = stringResource(R.string.format_serving_standard_no_grams),
                                            supplementOneServingFormatted = pluralStringResource(
                                                R.plurals.format_serving_count,
                                                pluralQuantityForServing(entry.servingAmount),
                                                formatServingQuantity(entry.servingAmount)
                                            )
                                        )
                                        Text(
                                            text = servingSubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        entry.safetyChip?.let { chip ->
                                            Spacer(modifier = Modifier.height(Spacing4))
                                            SafetyDiaryEntryChip(
                                                chip = chip,
                                                modifier = Modifier.testTag("diary_entry_safety_chip_${entry.id}")
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(Spacing8))

                                    val caloriesText = if (entry.displayCalories == "–") {
                                        "–"
                                    } else {
                                        stringResource(R.string.format_kcal, entry.displayCalories)
                                    }
                                    Text(
                                        text = caloriesText,
                                        style = if (isEditorial) leafTokens.monoSm else MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(Spacing4))

                        if (isEditorial) {
                            OutlinedButton(
                                onClick = { onAddFoodToMeal(mealSection.mealType, uiState.epochDay) },
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    contentColor = MaterialTheme.colorScheme.primary
                                ),
                                border = BorderStroke(leafTokens.cardBorderWidth, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .heightIn(min = MinTouchTarget)
                                    .testTag("add_food_${mealSection.mealType.name.lowercase()}")
                            ) {
                                Text(
                                    text = stringResource(R.string.action_add_food_meal),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        } else {
                            TextButton(
                                onClick = { onAddFoodToMeal(mealSection.mealType, uiState.epochDay) },
                                modifier = Modifier
                                    .heightIn(min = MinTouchTarget)
                                    .testTag("add_food_${mealSection.mealType.name.lowercase()}")
                            ) {
                                Text(
                                    text = stringResource(R.string.action_add_food_meal),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing32))
        }
    }

        if (snackbarHostState == null) {
            LeafSnackbarHost(
                hostState = activeSnackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .testTag("diary_snackbar_host")
            )
        }
    }
}

@Composable
private fun DiaryDateStepButton(
    onClick: () -> Unit,
    isNext: Boolean,
    contentDesc: String,
    isEditorial: Boolean,
    testTag: String
) {
    val leafTokens = LocalLeafTokens.current
    val icon = if (isNext) Icons.AutoMirrored.Filled.ArrowForward else Icons.AutoMirrored.Filled.ArrowBack
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(MinTouchTarget)
            .testTag(testTag)
    ) {
        if (isEditorial) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(leafTokens.compactIconButtonSize)
                    .background(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = MaterialTheme.shapes.small
                    )
                    .border(
                        width = leafTokens.cardBorderWidth,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = MaterialTheme.shapes.small
                    )
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDesc,
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun MacroBlockItem(
    label: String,
    currentG: Double,
    targetG: Double,
    color: Color,
    testTag: String
) {
    val leafTokens = LocalLeafTokens.current
    val isEditorial = leafTokens.isEditorial
    val barHeight = if (isEditorial) MacroProgressBarHeight else MacroBarHeight
    val barShape = if (isEditorial) MaterialTheme.shapes.extraSmall else CircleShape
    val fraction = if (targetG > 0.0) (currentG / targetG).coerceIn(0.0, 1.0).toFloat() else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(MacroColorDotSize)
                        .background(color = color, shape = CircleShape)
                )
                Spacer(modifier = Modifier.width(Spacing8))
                Text(
                    text = label,
                    style = if (isEditorial) {
                        MaterialTheme.typography.labelSmall
                    } else {
                        MaterialTheme.typography.bodySmall
                    },
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = stringResource(
                    R.string.format_macro_ratio,
                    String.format(Locale.US, "%.0f", currentG),
                    String.format(Locale.US, "%.0f", targetG)
                ),
                style = if (isEditorial) leafTokens.monoSm else MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(Spacing4))
        // Rounded track (calorieTrack color) and fill without end-of-track dots
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .background(
                    color = LocalMacroColors.current.calorieTrack,
                    shape = barShape
                )
        ) {
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .background(
                            color = color,
                            shape = barShape
                        )
                )
            }
        }
    }
}

@Composable
internal fun DiaryEnergyLine(
    energy: DiaryEnergyUi?,
    modifier: Modifier = Modifier,
    centered: Boolean = false
) {
    if (energy == null || energy.status == DiaryEnergyStatus.OFF) return

    val align = if (centered) TextAlign.Center else TextAlign.Start
    val horizontalAlign = if (centered) Alignment.CenterHorizontally else Alignment.Start

    val primaryText = when (energy.status) {
        DiaryEnergyStatus.OFF -> return
        DiaryEnergyStatus.ACTIVE -> when (energy.mode) {
            TrackerEnergyMode.EXTRA_ROOM -> stringResource(
                R.string.tracker_energy_diary_extra_room,
                String.format(Locale.US, "%.0f", energy.extraRoomKcal)
            )
            TrackerEnergyMode.DYNAMIC_BUDGET -> stringResource(
                R.string.tracker_energy_diary_dynamic_budget,
                String.format(Locale.US, "%.0f", energy.dynamicBudgetKcal),
                String.format(Locale.US, "%.0f", energy.baseDynamicBudgetKcal),
                String.format(Locale.US, "%.0f", energy.trackerActiveKcal)
            )
        }
        DiaryEnergyStatus.NO_PERMISSION -> stringResource(R.string.tracker_energy_diary_no_permission)
        DiaryEnergyStatus.UNAVAILABLE -> stringResource(R.string.tracker_energy_diary_unavailable)
        DiaryEnergyStatus.NO_DATA -> stringResource(R.string.tracker_energy_diary_no_data)
        DiaryEnergyStatus.ERROR -> stringResource(R.string.tracker_energy_diary_error)
    }

    val showAlreadyInTargetSubline =
        energy.status == DiaryEnergyStatus.ACTIVE &&
            energy.mode == TrackerEnergyMode.EXTRA_ROOM &&
            energy.alreadyInTargetKcal.roundToInt() > 0

    Column(
        horizontalAlignment = horizontalAlign,
        modifier = modifier
            .fillMaxWidth()
            .testTag("diary_energy_line")
    ) {
        Text(
            text = primaryText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = align,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("diary_energy_primary_text")
        )
        if (showAlreadyInTargetSubline) {
            Spacer(modifier = Modifier.height(Spacing4))
            Text(
                text = stringResource(
                    R.string.tracker_energy_diary_already_in_target,
                    String.format(Locale.US, "%.0f", energy.trackerActiveKcal),
                    String.format(Locale.US, "%.0f", energy.alreadyInTargetKcal)
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = align,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diary_energy_subline")
            )
        }
    }
}
