package com.example.bodymeasurements.ui

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bodymeasurements.data.BodyMeasurementRepository
import com.example.bodymeasurements.data.DefaultBodyMeasurementRepository
import com.example.bodymeasurements.domain.AdoptSingleOutcome
import com.example.bodymeasurements.domain.BodyMeasurementAdoptionManager
import com.example.bodymeasurements.domain.BodyMeasurementInputError
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.bodymeasurements.domain.BodyMeasurementSyncError
import com.example.bodymeasurements.domain.BodyMeasurementSyncUseCase
import com.example.bodymeasurements.domain.BodyMeasurementUnitConverter
import com.example.bodymeasurements.domain.BodyMeasurementValidationResult
import com.example.bodymeasurements.domain.BodyMeasurementValidator
import com.example.bodymeasurements.domain.MeasurementDisplayUnitConfig
import com.example.bodymeasurements.domain.WeightConflictChoice
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.settings.data.AppSettings
import com.example.settings.data.CircumferenceUnit
import com.example.settings.domain.HeightUnit
import com.example.weight.data.WeightEntryEntity
import com.example.weight.data.WeightEntryRepository
import com.example.weight.domain.ProfileWeightPrompt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

class BodyMeasurementsViewModel(
    private val bodyMeasurementRepository: BodyMeasurementRepository,
    private val weightEntryRepository: WeightEntryRepository,
    private val gateway: HealthConnectGateway,
    private val syncUseCase: BodyMeasurementSyncUseCase,
    private val adoptionManager: BodyMeasurementAdoptionManager,
    private val appSettings: AppSettings,
    private val loggableMetrics: List<BodyMeasurementMetricType> = BodyMeasurementsUiState.ALL_LOGGABLE_METRICS,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zoneIdProvider: () -> ZoneId = { clock.zone }
) : ViewModel() {

    private val _interactionState = MutableStateFlow(
        InteractionState(
            hcBannerState = if (appSettings.bodyMeasurementsHcEnabled.value) {
                BodyMeasurementsHcBannerState.NeedsGrant
            } else {
                BodyMeasurementsHcBannerState.Disabled
            }
        )
    )

    private val _events = Channel<BodyMeasurementsUiEvent>(Channel.BUFFERED)
    val events: Flow<BodyMeasurementsUiEvent> = _events.receiveAsFlow()

    private var hasPermissionDenial = false

    private val repoFlow = combine(
        bodyMeasurementRepository.observeAllAdopted(),
        bodyMeasurementRepository.observePending(),
        weightEntryRepository.observeLatest()
    ) { adopted, pending, latestWeight ->
        val grouped = adopted
            .filter { it.metricType != BodyMeasurementMetricType.WEIGHT }
            .sortedWith(
                compareByDescending<BodyMeasurementRecord> { it.measuredAtMs }
                    .thenByDescending { it.id }
            )
            .groupBy { it.metricType }
            .mapValues { (_, list) -> list.take(MAX_HISTORY_PER_METRIC) }
        val sortedPending = pending.sortedWith(
            compareByDescending<BodyMeasurementRecord> { it.measuredAtMs }
                .thenByDescending { it.id }
        )
        RepoDataSnapshot(
            adoptedByMetric = grouped,
            pendingRecords = sortedPending,
            latestWeightEntry = latestWeight
        )
    }

    private val settingsFlow = combine(
        appSettings.profileSettings,
        appSettings.circumferenceUnit,
        appSettings.bodyMeasurementsHcEnabled,
        appSettings.bodyMeasurementsLastSyncMs
    ) { profile, circumferenceUnit, hcEnabled, lastSyncMs ->
        SettingsDataSnapshot(
            unitConfig = MeasurementDisplayUnitConfig(
                weightUnit = profile.weightUnit,
                heightUnit = profile.heightUnit,
                circumferenceUnit = circumferenceUnit
            ),
            hcEnabled = hcEnabled,
            lastSyncMs = lastSyncMs
        )
    }

    val uiState: StateFlow<BodyMeasurementsUiState> = combine(
        repoFlow,
        settingsFlow,
        _interactionState
    ) { repo, settings, interaction ->
        val effectiveBanner = if (!settings.hcEnabled) {
            BodyMeasurementsHcBannerState.Disabled
        } else {
            interaction.hcBannerState
        }
        val latestWaistCm = repo.adoptedByMetric[BodyMeasurementMetricType.WAIST_CIRCUMFERENCE]?.firstOrNull()?.valueCanonical
        val latestHipCm = repo.adoptedByMetric[BodyMeasurementMetricType.HIP_CIRCUMFERENCE]?.firstOrNull()?.valueCanonical
        val waistToHipRatio = if (latestWaistCm != null && latestHipCm != null) {
            BodyMeasurementUnitConverter.computeWaistToHipRatio(latestWaistCm, latestHipCm)
        } else {
            null
        }
        BodyMeasurementsUiState(
            unitConfig = settings.unitConfig,
            todayEpochDay = LocalDate.now(clock).toEpochDay(),
            hcEnabled = settings.hcEnabled,
            hcBannerState = effectiveBanner,
            isSyncing = interaction.isSyncing,
            lastSyncMs = settings.lastSyncMs,
            lastSyncSkippedCount = interaction.lastSyncSkippedCount,
            pendingRecords = repo.pendingRecords,
            latestWeightEntry = repo.latestWeightEntry,
            adoptedByMetric = repo.adoptedByMetric,
            waistToHipRatio = waistToHipRatio,
            expandedMetrics = interaction.expandedMetrics,
            availableManualMetrics = loggableMetrics.filter { it != BodyMeasurementMetricType.WEIGHT },
            manualEntryDialog = interaction.manualEntryDialog,
            unusualAdoptDialog = interaction.unusualAdoptDialog,
            weightConflictDialog = interaction.weightConflictDialog,
            profileWeightPrompt = interaction.profileWeightPrompt,
            deleteConfirmRecord = interaction.deleteConfirmRecord
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BodyMeasurementsUiState(
            unitConfig = MeasurementDisplayUnitConfig(
                weightUnit = appSettings.profileSettings.value.weightUnit,
                heightUnit = appSettings.profileSettings.value.heightUnit,
                circumferenceUnit = appSettings.circumferenceUnit.value
            ),
            todayEpochDay = LocalDate.now(clock).toEpochDay(),
            hcEnabled = appSettings.bodyMeasurementsHcEnabled.value,
            hcBannerState = _interactionState.value.hcBannerState,
            lastSyncMs = appSettings.bodyMeasurementsLastSyncMs.value,
            availableManualMetrics = loggableMetrics.filter { it != BodyMeasurementMetricType.WEIGHT }
        )
    )

    fun requiredBodyMeasurementPermissions(): Set<String> = gateway.bodyMeasurementPermissions()

    fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>> =
        gateway.createPermissionRequestContract()

    fun createHealthConnectSettingsIntent(): Intent =
        gateway.createHealthConnectSettingsIntent()

    fun onScreenActive() {
        viewModelScope.launch {
            refreshPermissionState()
        }
    }

    fun setHealthConnectEnabled(enabled: Boolean) {
        appSettings.setBodyMeasurementsHcEnabled(enabled)
        if (!enabled) {
            _interactionState.update { it.copy(hcBannerState = BodyMeasurementsHcBannerState.Disabled) }
        } else {
            viewModelScope.launch {
                refreshPermissionState()
            }
        }
    }

    fun onPermissionResult(grantedPermissions: Set<String>) {
        if (!appSettings.bodyMeasurementsHcEnabled.value) return
        val banner = evaluateGrantedBanner(grantedPermissions, fromPermissionPrompt = true)
        _interactionState.update { it.copy(hcBannerState = banner) }
    }

    fun syncNow() {
        if (_interactionState.value.isSyncing) return
        viewModelScope.launch {
            _interactionState.update { it.copy(isSyncing = true) }
            try {
                val result = syncUseCase.sync()
                _interactionState.update {
                    it.copy(
                        isSyncing = false,
                        lastSyncSkippedCount = result.skippedImpossibleCount
                    )
                }
                refreshPermissionState()
                when (result.errorType) {
                    BodyMeasurementSyncError.NONE -> {
                        if (result.importedCount > 0) {
                            _events.send(BodyMeasurementsUiEvent.SyncImported(result.importedCount))
                        } else {
                            _events.send(BodyMeasurementsUiEvent.SyncUpToDate)
                        }
                    }
                    BodyMeasurementSyncError.PARTIAL_READ_FAILURE ->
                        _events.send(BodyMeasurementsUiEvent.SyncPartialFailure)
                    BodyMeasurementSyncError.READ_FAILED ->
                        _events.send(BodyMeasurementsUiEvent.SyncFailed)
                    BodyMeasurementSyncError.DISABLED,
                    BodyMeasurementSyncError.HEALTH_CONNECT_UNAVAILABLE,
                    BodyMeasurementSyncError.HEALTH_CONNECT_UPDATE_REQUIRED,
                    BodyMeasurementSyncError.NO_PERMISSIONS_GRANTED -> Unit
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _interactionState.update { it.copy(isSyncing = false) }
                _events.send(BodyMeasurementsUiEvent.SyncFailed)
            }
        }
    }

    fun onAdoptPendingClicked(recordId: Long) {
        viewModelScope.launch {
            handleAdoptOutcome(adoptionManager.adoptSingle(recordId, confirmedUnusual = false))
        }
    }

    fun confirmUnusualAdopt() {
        val record = _interactionState.value.unusualAdoptDialog ?: return
        _interactionState.update { it.copy(unusualAdoptDialog = null) }
        viewModelScope.launch {
            handleAdoptOutcome(adoptionManager.adoptSingle(record.id, confirmedUnusual = true))
        }
    }

    fun dismissUnusualAdoptDialog() {
        _interactionState.update { it.copy(unusualAdoptDialog = null) }
    }

    fun resolveWeightConflict(choice: WeightConflictChoice) {
        val conflict = _interactionState.value.weightConflictDialog ?: return
        _interactionState.update { it.copy(weightConflictDialog = null) }
        viewModelScope.launch {
            handleAdoptOutcome(adoptionManager.resolveWeightConflict(conflict.importedRecord.id, choice))
        }
    }

    fun dismissWeightConflictDialog() {
        _interactionState.update { it.copy(weightConflictDialog = null) }
    }

    fun onDismissPendingClicked(recordId: Long) {
        viewModelScope.launch {
            adoptionManager.dismissPending(recordId)
        }
    }

    fun onAdoptAllClicked() {
        viewModelScope.launch {
            val result = adoptionManager.adoptAllTypical()
            if (result.profileWeightPrompt != null) {
                _interactionState.update { it.copy(profileWeightPrompt = result.profileWeightPrompt) }
            }
            _events.send(BodyMeasurementsUiEvent.AdoptAllCompleted(result))
        }
    }

    fun confirmProfileWeightUpdate() {
        val prompt = _interactionState.value.profileWeightPrompt ?: return
        adoptionManager.confirmProfileWeightUpdate(prompt)
        _interactionState.update { it.copy(profileWeightPrompt = null) }
    }

    fun dismissProfileWeightPrompt() {
        _interactionState.update { it.copy(profileWeightPrompt = null) }
    }

    fun toggleMetricExpanded(metricType: BodyMeasurementMetricType) {
        _interactionState.update { state ->
            val updated = if (metricType in state.expandedMetrics) {
                state.expandedMetrics - metricType
            } else {
                state.expandedMetrics + metricType
            }
            state.copy(expandedMetrics = updated)
        }
    }

    fun requestDeleteRecord(record: BodyMeasurementRecord) {
        _interactionState.update { it.copy(deleteConfirmRecord = record) }
    }

    fun confirmDeleteRecord() {
        val record = _interactionState.value.deleteConfirmRecord ?: return
        _interactionState.update { it.copy(deleteConfirmRecord = null) }
        viewModelScope.launch {
            adoptionManager.deleteRecord(record.id)
        }
    }

    fun dismissDeleteConfirmDialog() {
        _interactionState.update { it.copy(deleteConfirmRecord = null) }
    }

    fun setCircumferenceUnit(unit: CircumferenceUnit) {
        appSettings.setCircumferenceUnit(unit)
    }

    fun openManualEntryDialog(preselectedMetric: BodyMeasurementMetricType? = null) {
        val allowed = loggableMetrics.filter { it != BodyMeasurementMetricType.WEIGHT }
        val initialMetric = preselectedMetric?.takeIf { it in allowed }
            ?: allowed.firstOrNull { it == BodyMeasurementMetricType.BODY_FAT }
            ?: allowed.first()
        _interactionState.update {
            it.copy(
                manualEntryDialog = ManualEntryDialogState(
                    selectedMetric = initialMetric,
                    selectedEpochDay = LocalDate.now(clock).toEpochDay()
                )
            )
        }
    }

    fun dismissManualEntryDialog() {
        _interactionState.update { it.copy(manualEntryDialog = null) }
    }

    fun selectManualMetric(metricType: BodyMeasurementMetricType) {
        if (metricType == BodyMeasurementMetricType.WEIGHT || metricType !in loggableMetrics) return
        _interactionState.update { state ->
            val dialog = state.manualEntryDialog ?: return@update state
            state.copy(
                manualEntryDialog = dialog.copy(
                    selectedMetric = metricType,
                    valueInput = "",
                    feetInput = "",
                    inchesInput = "",
                    sourceLabelInput = "",
                    inputError = null,
                    unitMixupHint = null,
                    unusualConfirmCanonicalValue = null
                )
            )
        }
    }

    fun onManualValueChanged(value: String) {
        _interactionState.update { state ->
            val dialog = state.manualEntryDialog ?: return@update state
            state.copy(
                manualEntryDialog = dialog.copy(
                    valueInput = value,
                    inputError = null,
                    unitMixupHint = null,
                    unusualConfirmCanonicalValue = null
                )
            )
        }
    }

    fun onManualFeetChanged(feet: String) {
        _interactionState.update { state ->
            val dialog = state.manualEntryDialog ?: return@update state
            state.copy(
                manualEntryDialog = dialog.copy(
                    feetInput = feet,
                    inputError = null,
                    unitMixupHint = null,
                    unusualConfirmCanonicalValue = null
                )
            )
        }
    }

    fun onManualInchesChanged(inches: String) {
        _interactionState.update { state ->
            val dialog = state.manualEntryDialog ?: return@update state
            state.copy(
                manualEntryDialog = dialog.copy(
                    inchesInput = inches,
                    inputError = null,
                    unitMixupHint = null,
                    unusualConfirmCanonicalValue = null
                )
            )
        }
    }

    fun onManualDateSelected(epochDay: Long) {
        val today = LocalDate.now(clock).toEpochDay()
        _interactionState.update { state ->
            val dialog = state.manualEntryDialog ?: return@update state
            val dateErr = if (BodyMeasurementValidator.isFutureDate(epochDay, today)) {
                BodyMeasurementInputError.FUTURE_DATE
            } else {
                null
            }
            state.copy(
                manualEntryDialog = dialog.copy(
                    selectedEpochDay = epochDay,
                    dateError = dateErr
                )
            )
        }
    }

    fun onManualSourceLabelChanged(sourceLabel: String) {
        _interactionState.update { state ->
            val dialog = state.manualEntryDialog ?: return@update state
            state.copy(
                manualEntryDialog = dialog.copy(
                    sourceLabelInput = sourceLabel.take(DefaultBodyMeasurementRepository.MAX_SOURCE_LABEL_LENGTH)
                )
            )
        }
    }

    fun onManualNoteChanged(note: String) {
        _interactionState.update { state ->
            val dialog = state.manualEntryDialog ?: return@update state
            state.copy(
                manualEntryDialog = dialog.copy(
                    noteInput = note.take(BodyMeasurementValidator.MAX_NOTE_LENGTH)
                )
            )
        }
    }

    fun submitManualEntry(confirmUnusual: Boolean = false) {
        val dialog = _interactionState.value.manualEntryDialog ?: return
        val metric = dialog.selectedMetric
        if (metric == BodyMeasurementMetricType.WEIGHT || metric !in loggableMetrics) return

        val today = LocalDate.now(clock).toEpochDay()
        if (BodyMeasurementValidator.isFutureDate(dialog.selectedEpochDay, today)) {
            _interactionState.update {
                it.copy(manualEntryDialog = dialog.copy(dateError = BodyMeasurementInputError.FUTURE_DATE))
            }
            return
        }

        val unitConfig = uiState.value.unitConfig
        val validation = if (metric == BodyMeasurementMetricType.HEIGHT && unitConfig.heightUnit == HeightUnit.FT_IN) {
            BodyMeasurementValidator.validateHeightFtInInput(dialog.feetInput, dialog.inchesInput)
        } else {
            BodyMeasurementValidator.validateManualInput(metric, dialog.valueInput, unitConfig)
        }

        when (validation) {
            is BodyMeasurementValidationResult.Invalid -> {
                _interactionState.update {
                    it.copy(
                        manualEntryDialog = dialog.copy(
                            inputError = validation.error,
                            unitMixupHint = validation.unitMixupHint,
                            unusualConfirmCanonicalValue = null
                        )
                    )
                }
            }
            is BodyMeasurementValidationResult.Valid -> {
                if (validation.isUnusual && !confirmUnusual) {
                    _interactionState.update {
                        it.copy(
                            manualEntryDialog = dialog.copy(
                                inputError = null,
                                unitMixupHint = null,
                                unusualConfirmCanonicalValue = validation.canonicalValue
                            )
                        )
                    }
                    return
                }

                val nowMs = clock.millis()
                val measuredAtMs = if (dialog.selectedEpochDay == today) {
                    nowMs
                } else {
                    LocalDate.ofEpochDay(dialog.selectedEpochDay)
                        .atTime(12, 0)
                        .atZone(zoneIdProvider())
                        .toInstant()
                        .toEpochMilli()
                }
                val note = BodyMeasurementValidator.sanitizeNote(dialog.noteInput)
                viewModelScope.launch {
                    bodyMeasurementRepository.insertManual(
                        metricType = metric,
                        canonicalValue = validation.canonicalValue,
                        measuredAtMs = measuredAtMs,
                        epochDay = dialog.selectedEpochDay,
                        note = note,
                        createdAt = nowMs,
                        sourceLabel = dialog.sourceLabelInput
                    )
                    _interactionState.update { it.copy(manualEntryDialog = null) }
                    _events.send(BodyMeasurementsUiEvent.ManualEntrySaved)
                }
            }
        }
    }

    fun dismissManualUnusualConfirm() {
        _interactionState.update { state ->
            val dialog = state.manualEntryDialog ?: return@update state
            state.copy(manualEntryDialog = dialog.copy(unusualConfirmCanonicalValue = null))
        }
    }

    private fun handleAdoptOutcome(outcome: AdoptSingleOutcome) {
        when (outcome) {
            is AdoptSingleOutcome.NeedsUnusualConfirmation ->
                _interactionState.update { it.copy(unusualAdoptDialog = outcome.record) }
            is AdoptSingleOutcome.ConflictExistingWeightDay ->
                _interactionState.update {
                    it.copy(
                        weightConflictDialog = BodyMeasurementWeightConflictState(
                            existingEntry = outcome.existingEntry,
                            importedRecord = outcome.importedRecord
                        )
                    )
                }
            is AdoptSingleOutcome.Adopted -> {
                if (outcome.profileWeightPrompt != null) {
                    _interactionState.update { it.copy(profileWeightPrompt = outcome.profileWeightPrompt) }
                }
            }
            is AdoptSingleOutcome.DismissedConflict,
            AdoptSingleOutcome.NotFoundOrNotPending -> Unit
        }
    }

    private suspend fun refreshPermissionState() {
        if (!appSettings.bodyMeasurementsHcEnabled.value) {
            _interactionState.update { it.copy(hcBannerState = BodyMeasurementsHcBannerState.Disabled) }
            return
        }
        val banner = try {
            when (gateway.getAvailability()) {
                HealthConnectAvailability.UNAVAILABLE -> BodyMeasurementsHcBannerState.Unavailable
                HealthConnectAvailability.UPDATE_REQUIRED -> BodyMeasurementsHcBannerState.UpdateRequired
                HealthConnectAvailability.AVAILABLE -> {
                    val granted = gateway.getGrantedPermissions()
                    evaluateGrantedBanner(granted, fromPermissionPrompt = false)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            hasPermissionDenial = true
            BodyMeasurementsHcBannerState.DeniedOpenSettings(
                missingMetrics = BodyMeasurementMetricType.HEALTH_CONNECT_METRICS
            )
        } catch (_: Exception) {
            BodyMeasurementsHcBannerState.DeniedOpenSettings(
                missingMetrics = BodyMeasurementMetricType.HEALTH_CONNECT_METRICS
            )
        }
        _interactionState.update { it.copy(hcBannerState = banner) }
    }

    private fun evaluateGrantedBanner(
        grantedPermissions: Set<String>,
        fromPermissionPrompt: Boolean
    ): BodyMeasurementsHcBannerState {
        val banner = BodyMeasurementsPermissionEvaluator.evaluateBanner(
            gateway = gateway,
            grantedPermissions = grantedPermissions,
            hasPermissionDenial = hasPermissionDenial || fromPermissionPrompt
        )
        hasPermissionDenial = when {
            banner == BodyMeasurementsHcBannerState.AllGranted -> false
            fromPermissionPrompt -> true
            else -> hasPermissionDenial
        }
        return banner
    }

    companion object {
        private const val MAX_HISTORY_PER_METRIC = 5
    }
}
