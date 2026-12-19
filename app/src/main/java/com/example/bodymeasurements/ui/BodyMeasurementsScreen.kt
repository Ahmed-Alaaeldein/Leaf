package com.example.bodymeasurements.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.WeightConflictChoice
import com.example.healthconnect.domain.HEALTH_CONNECT_PLAY_STORE_URI
import com.example.healthconnect.ui.openHealthConnectSettings
import com.example.settings.data.CircumferenceUnit
import com.example.ui.theme.LeafNavIconBox
import com.example.ui.theme.LeafSnackbarHost
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.ScreenMaxWidth
import com.example.ui.theme.Spacing12
import com.example.ui.theme.Spacing16
import com.example.ui.theme.Spacing8
import com.example.ui.theme.leafButtonShape
import com.example.ui.theme.leafPick
import com.example.ui.theme.leafPrimaryButtonColors
import com.example.ui.theme.leafTopBarBorder
import com.example.ui.theme.leafTopBarColors
import com.example.util.PinnedLocaleFormatters
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.ZoneId

@Composable
fun BodyMeasurementsScreen(
    viewModel: BodyMeasurementsViewModel,
    onNavigateBack: () -> Unit,
    onOpenWeightLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Health Connect permission launcher lives ONLY on BodyMeasurementsScreen.
    val permissionContract = remember(viewModel) {
        viewModel.createPermissionRequestContract()
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = permissionContract
    ) { granted ->
        viewModel.onPermissionResult(granted)
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onScreenActive()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            val message = when (event) {
                is BodyMeasurementsUiEvent.SyncImported ->
                    context.getString(R.string.body_meas_sync_result_imported, event.count)
                BodyMeasurementsUiEvent.SyncUpToDate ->
                    context.getString(R.string.body_meas_sync_result_up_to_date)
                BodyMeasurementsUiEvent.SyncPartialFailure ->
                    context.getString(R.string.body_meas_hc_sync_partial_failed)
                BodyMeasurementsUiEvent.SyncFailed ->
                    context.getString(R.string.body_meas_hc_sync_failed)
                is BodyMeasurementsUiEvent.AdoptAllCompleted ->
                    context.getString(R.string.body_meas_adopt_all_result, event.result.adoptedCount)
                BodyMeasurementsUiEvent.ManualEntrySaved -> null
            }
            if (message != null) {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
            }
        }
    }

    BodyMeasurementsScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onOpenWeightLog = onOpenWeightLog,
        onToggleHcEnabled = viewModel::setHealthConnectEnabled,
        onGrantPermissionsClick = {
            permissionLauncher.launch(viewModel.requiredBodyMeasurementPermissions())
        },
        onInstallOrUpdateClick = {
            openPlayStore(context) { msg ->
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                }
            }
        },
        onOpenHcSettingsClick = {
            openHealthConnectSettings(
                context = context,
                intent = viewModel.createHealthConnectSettingsIntent()
            ) { msg ->
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                }
            }
        },
        onSyncNowClick = viewModel::syncNow,
        onAdoptAll = viewModel::onAdoptAllClicked,
        onAdoptSingle = viewModel::onAdoptPendingClicked,
        onDismissSingle = viewModel::onDismissPendingClicked,
        onOpenManualDialog = viewModel::openManualEntryDialog,
        onToggleMetricExpanded = viewModel::toggleMetricExpanded,
        onDeleteRecord = viewModel::requestDeleteRecord,
        onSelectCircumferenceUnit = viewModel::setCircumferenceUnit,
        onSelectManualMetric = viewModel::selectManualMetric,
        onManualValueChanged = viewModel::onManualValueChanged,
        onManualFeetChanged = viewModel::onManualFeetChanged,
        onManualInchesChanged = viewModel::onManualInchesChanged,
        onManualDateSelected = viewModel::onManualDateSelected,
        onManualSourceLabelChanged = viewModel::onManualSourceLabelChanged,
        onManualNoteChanged = viewModel::onManualNoteChanged,
        onSubmitManualEntry = { viewModel.submitManualEntry(confirmUnusual = false) },
        onConfirmManualUnusualSave = { viewModel.submitManualEntry(confirmUnusual = true) },
        onDismissManualUnusual = viewModel::dismissManualUnusualConfirm,
        onDismissManualDialog = viewModel::dismissManualEntryDialog,
        onConfirmUnusualAdopt = viewModel::confirmUnusualAdopt,
        onDismissUnusualAdopt = viewModel::dismissUnusualAdoptDialog,
        onResolveWeightConflict = viewModel::resolveWeightConflict,
        onDismissWeightConflict = viewModel::dismissWeightConflictDialog,
        onConfirmProfileWeightUpdate = viewModel::confirmProfileWeightUpdate,
        onDismissProfileWeightPrompt = viewModel::dismissProfileWeightPrompt,
        onConfirmDelete = viewModel::confirmDeleteRecord,
        onDismissDelete = viewModel::dismissDeleteConfirmDialog,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyMeasurementsScreenContent(
    uiState: BodyMeasurementsUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    zoneId: ZoneId = ZoneId.systemDefault(),
    onNavigateBack: () -> Unit = {},
    onOpenWeightLog: () -> Unit = {},
    onToggleHcEnabled: (Boolean) -> Unit = {},
    onGrantPermissionsClick: () -> Unit = {},
    onInstallOrUpdateClick: () -> Unit = {},
    onOpenHcSettingsClick: () -> Unit = {},
    onSyncNowClick: () -> Unit = {},
    onAdoptAll: () -> Unit = {},
    onAdoptSingle: (Long) -> Unit = {},
    onDismissSingle: (Long) -> Unit = {},
    onOpenManualDialog: (BodyMeasurementMetricType?) -> Unit = {},
    onToggleMetricExpanded: (BodyMeasurementMetricType) -> Unit = {},
    onDeleteRecord: (com.example.bodymeasurements.domain.BodyMeasurementRecord) -> Unit = {},
    onSelectCircumferenceUnit: (CircumferenceUnit) -> Unit = {},
    onSelectManualMetric: (BodyMeasurementMetricType) -> Unit = {},
    onManualValueChanged: (String) -> Unit = {},
    onManualFeetChanged: (String) -> Unit = {},
    onManualInchesChanged: (String) -> Unit = {},
    onManualDateSelected: (Long) -> Unit = {},
    onManualSourceLabelChanged: (String) -> Unit = {},
    onManualNoteChanged: (String) -> Unit = {},
    onSubmitManualEntry: () -> Unit = {},
    onConfirmManualUnusualSave: () -> Unit = {},
    onDismissManualUnusual: () -> Unit = {},
    onDismissManualDialog: () -> Unit = {},
    onConfirmUnusualAdopt: () -> Unit = {},
    onDismissUnusualAdopt: () -> Unit = {},
    onResolveWeightConflict: (WeightConflictChoice) -> Unit = {},
    onDismissWeightConflict: () -> Unit = {},
    onConfirmProfileWeightUpdate: () -> Unit = {},
    onDismissProfileWeightPrompt: () -> Unit = {},
    onConfirmDelete: () -> Unit = {},
    onDismissDelete: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val displayLocale = com.example.util.AppLocaleHolder.current
    val dateFormatter = remember(displayLocale) { PinnedLocaleFormatters.dateOfPattern("MMM d, yyyy", displayLocale) }
    val hasManualCompositionEntries = remember(uiState.adoptedByMetric) {
        BodyMeasurementsUiState.MANUAL_COMPOSITION_METRICS.any {
            !uiState.adoptedByMetric[it].isNullOrEmpty()
        }
    }
    val hasCircumferenceEntries = remember(uiState.adoptedByMetric) {
        BodyMeasurementsUiState.CIRCUMFERENCE_METRICS.any {
            !uiState.adoptedByMetric[it].isNullOrEmpty()
        }
    }

    uiState.manualEntryDialog?.let { dialogState ->
        BodyMeasurementsManualEntryDialog(
            dialogState = dialogState,
            availableMetrics = uiState.availableManualMetrics,
            unitConfig = uiState.unitConfig,
            todayEpochDay = uiState.todayEpochDay,
            dateFormatter = dateFormatter,
            onSelectMetric = onSelectManualMetric,
            onValueChanged = onManualValueChanged,
            onFeetChanged = onManualFeetChanged,
            onInchesChanged = onManualInchesChanged,
            onDateSelected = onManualDateSelected,
            onSourceLabelChanged = onManualSourceLabelChanged,
            onNoteChanged = onManualNoteChanged,
            onSaveClick = onSubmitManualEntry,
            onDismiss = onDismissManualDialog,
            onOpenWeightLog = onOpenWeightLog
        )

        if (dialogState.unusualConfirmCanonicalValue != null) {
            ManualUnusualSaveConfirmDialog(
                metricType = dialogState.selectedMetric,
                unitConfig = uiState.unitConfig,
                onConfirmSaveAnyway = onConfirmManualUnusualSave,
                onDismiss = onDismissManualUnusual
            )
        }
    }

    uiState.unusualAdoptDialog?.let { record ->
        UnusualAdoptConfirmDialog(
            record = record,
            unitConfig = uiState.unitConfig,
            onConfirmAdoptAnyway = onConfirmUnusualAdopt,
            onDismiss = onDismissUnusualAdopt
        )
    }

    uiState.weightConflictDialog?.let { conflict ->
        BodyMeasurementWeightConflictDialog(
            conflict = conflict,
            weightUnit = uiState.unitConfig.weightUnit,
            dateFormatter = dateFormatter,
            onResolve = onResolveWeightConflict,
            onDismiss = onDismissWeightConflict
        )
    }

    uiState.profileWeightPrompt?.let { prompt ->
        BodyMeasurementProfileWeightLinkDialog(
            prompt = prompt,
            weightUnit = uiState.unitConfig.weightUnit,
            onConfirm = onConfirmProfileWeightUpdate,
            onDismiss = onDismissProfileWeightPrompt
        )
    }

    uiState.deleteConfirmRecord?.let { rec ->
        BodyMeasurementDeleteConfirmDialog(
            record = rec,
            unitConfig = uiState.unitConfig,
            onConfirmDelete = onConfirmDelete,
            onDismiss = onDismissDelete
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("body_meas_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.body_meas_screen_title),
                        style = leafPick(LocalTextStyle.current) { MaterialTheme.typography.headlineSmall },
                        modifier = Modifier.testTag("body_meas_screen_title")
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("body_meas_back_button")
                    ) {
                        LeafNavIconBox {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back)
                            )
                        }
                    }
                },
                colors = leafPick(TopAppBarDefaults.topAppBarColors()) { leafTopBarColors() },
                modifier = Modifier.leafTopBarBorder()
            )
        },
        snackbarHost = { LeafSnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(Spacing12),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = ScreenMaxWidth)
                    .padding(horizontal = Spacing16, vertical = Spacing12)
                    .testTag("body_meas_list")
            ) {
                item(key = "log_action") {
                    Button(
                        onClick = { onOpenManualDialog(null) },
                        shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
                        colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MinTouchTarget)
                            .testTag("body_meas_log_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(Spacing8))
                        Text(text = stringResource(R.string.body_meas_log_action))
                    }
                }

                item(key = "sync_card") {
                    BodyMeasurementsSyncCard(
                        hcEnabled = uiState.hcEnabled,
                        bannerState = uiState.hcBannerState,
                        isSyncing = uiState.isSyncing,
                        lastSyncMs = uiState.lastSyncMs,
                        zoneId = zoneId,
                        onToggleHcEnabled = onToggleHcEnabled,
                        onGrantPermissionsClick = onGrantPermissionsClick,
                        onInstallOrUpdateClick = onInstallOrUpdateClick,
                        onOpenHcSettingsClick = onOpenHcSettingsClick,
                        onSyncNowClick = onSyncNowClick
                    )
                }

                if (uiState.pendingRecords.isNotEmpty() || uiState.lastSyncSkippedCount > 0) {
                    item(key = "imported_section") {
                        BodyMeasurementsImportedSection(
                            pendingRecords = uiState.pendingRecords,
                            skippedImpossibleCount = uiState.lastSyncSkippedCount,
                            unitConfig = uiState.unitConfig,
                            zoneId = zoneId,
                            onAdoptAll = onAdoptAll,
                            onAdoptSingle = onAdoptSingle,
                            onDismissSingle = onDismissSingle
                        )
                    }
                }

                item(key = "weight_link_card") {
                    BodyMeasurementsWeightLinkCard(
                        latestWeight = uiState.latestWeightEntry,
                        weightUnit = uiState.unitConfig.weightUnit,
                        todayEpochDay = uiState.todayEpochDay,
                        dateFormatter = dateFormatter,
                        onOpenWeightLog = onOpenWeightLog
                    )
                }

                item(key = "hc_metrics_header") {
                    Text(
                        text = stringResource(R.string.body_meas_section_health_connect_metrics),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("body_meas_metrics_section_title")
                    )
                }

                items(
                    items = BodyMeasurementsUiState.HC_DISPLAY_METRICS,
                    key = { "metric_${it.dbKey}" }
                ) { metric ->
                    val records = uiState.adoptedByMetric[metric].orEmpty()
                    BodyMeasurementMetricCard(
                        metricType = metric,
                        records = records,
                        unitConfig = uiState.unitConfig,
                        isExpanded = metric in uiState.expandedMetrics,
                        dateFormatter = dateFormatter,
                        onAddClick = { onOpenManualDialog(metric) },
                        onToggleExpand = { onToggleMetricExpanded(metric) },
                        onDeleteRecord = onDeleteRecord
                    )
                }

                item(key = "manual_composition_header") {
                    Text(
                        text = stringResource(R.string.body_meas_section_manual_composition),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("body_meas_manual_composition_section_title")
                    )
                }

                if (!hasManualCompositionEntries) {
                    item(key = "manual_composition_empty") {
                        BodyMeasurementsSectionEmptyNote(
                            text = stringResource(R.string.body_meas_empty_manual_composition),
                            testTag = "body_meas_manual_composition_empty"
                        )
                    }
                }

                items(
                    items = BodyMeasurementsUiState.MANUAL_COMPOSITION_METRICS,
                    key = { "metric_${it.dbKey}" }
                ) { metric ->
                    val records = uiState.adoptedByMetric[metric].orEmpty()
                    BodyMeasurementMetricCard(
                        metricType = metric,
                        records = records,
                        unitConfig = uiState.unitConfig,
                        isExpanded = metric in uiState.expandedMetrics,
                        dateFormatter = dateFormatter,
                        onAddClick = { onOpenManualDialog(metric) },
                        onToggleExpand = { onToggleMetricExpanded(metric) },
                        onDeleteRecord = onDeleteRecord
                    )
                }

                item(key = "circumferences_header") {
                    Text(
                        text = stringResource(R.string.body_meas_section_circumferences),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("body_meas_circumferences_section_title")
                    )
                }

                item(key = "circumference_unit_card") {
                    BodyMeasurementsCircumferenceUnitCard(
                        selectedUnit = uiState.unitConfig.circumferenceUnit,
                        onSelectUnit = onSelectCircumferenceUnit
                    )
                }

                uiState.waistToHipRatio?.let { ratio ->
                    item(key = "waist_to_hip_ratio_card") {
                        BodyMeasurementsWaistToHipRatioCard(ratio = ratio)
                    }
                }

                if (!hasCircumferenceEntries) {
                    item(key = "circumferences_empty") {
                        BodyMeasurementsSectionEmptyNote(
                            text = stringResource(R.string.body_meas_empty_circumferences),
                            testTag = "body_meas_circumferences_empty"
                        )
                    }
                }

                items(
                    items = BodyMeasurementsUiState.CIRCUMFERENCE_METRICS,
                    key = { "metric_${it.dbKey}" }
                ) { metric ->
                    val records = uiState.adoptedByMetric[metric].orEmpty()
                    BodyMeasurementMetricCard(
                        metricType = metric,
                        records = records,
                        unitConfig = uiState.unitConfig,
                        isExpanded = metric in uiState.expandedMetrics,
                        dateFormatter = dateFormatter,
                        onAddClick = { onOpenManualDialog(metric) },
                        onToggleExpand = { onToggleMetricExpanded(metric) },
                        onDeleteRecord = onDeleteRecord
                    )
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(Spacing16))
                }
            }
        }
    }
}

private fun openPlayStore(
    context: Context,
    onFailure: (String) -> Unit
) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setPackage("com.android.vending")
        data = Uri.parse(HEALTH_CONNECT_PLAY_STORE_URI)
        putExtra("overlay", true)
        putExtra("callerId", context.packageName)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(HEALTH_CONNECT_PLAY_STORE_URI))
        try {
            context.startActivity(fallback)
        } catch (_: Exception) {
            onFailure(context.getString(R.string.health_connect_play_store_unavailable))
        }
    } catch (_: Exception) {
        onFailure(context.getString(R.string.health_connect_play_store_unavailable))
    }
}
