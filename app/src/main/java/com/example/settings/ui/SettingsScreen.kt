package com.example.settings.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.hydration.ui.HydrationSettingsCard
import com.example.ui.components.appSwitchColors
import com.example.ui.components.appSwitchThumbContent
import com.example.settings.data.*
import com.example.settings.domain.*
import com.example.settings.icon.LauncherIconOption
import com.example.ui.theme.*
import com.example.util.findActivity
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToTargets: () -> Unit,
    onNavigateToLicenses: () -> Unit = {},
    onNavigateToMuscle3dLab: () -> Unit = {},
    onNavigateToExportData: () -> Unit = {},
    onNavigateToBackupRestore: () -> Unit = {},
    onNavigateToHealthConnect: () -> Unit = {},
    onNavigateToDiagnostics: () -> Unit = {},
    onShowMessage: suspend (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currentTheme by viewModel.themeMode.collectAsStateWithLifecycle()
    val currentVisualTheme by viewModel.appVisualTheme.collectAsStateWithLifecycle()
    val currentMuscleMapLook by viewModel.muscleMapLook.collectAsStateWithLifecycle()
    val liquidGlassBarEnabled by viewModel.liquidGlassBarEnabled.collectAsStateWithLifecycle()
    val liquidGlassReduceOnPowerSave by viewModel.liquidGlassReduceOnPowerSave.collectAsStateWithLifecycle()
    val currentAppLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    val profileSettings by viewModel.profileSettings.collectAsStateWithLifecycle()
    val isProfileSaved by viewModel.profileSaved.collectAsStateWithLifecycle()
    val calorieTarget by viewModel.calorieTargetKcal.collectAsStateWithLifecycle()
    val onlineBarcodeLookupEnabled by viewModel.onlineBarcodeLookupEnabled.collectAsStateWithLifecycle()
    val muscleMappingMode by viewModel.muscleMappingMode.collectAsStateWithLifecycle()
    val restTimerAutoStart by viewModel.restTimerAutoStart.collectAsStateWithLifecycle()
    val restTimerDefaultSeconds by viewModel.restTimerDefaultSeconds.collectAsStateWithLifecycle()
    val restTimerVibrate by viewModel.restTimerVibrate.collectAsStateWithLifecycle()
    val lastBackupTimestampMs by viewModel.lastBackupTimestampMs.collectAsStateWithLifecycle()
    val selectedIconId by viewModel.selectedIconId.collectAsStateWithLifecycle()
    val iconSwitchErrorRes by viewModel.iconSwitchErrorRes.collectAsStateWithLifecycle()
    val launcherIconOptions = viewModel.launcherIconOptions
    val trackerEnergyEnabled by viewModel.trackerEnergyEnabled.collectAsStateWithLifecycle()
    val trackerEnergyMode by viewModel.trackerEnergyMode.collectAsStateWithLifecycle()
    val vitalsDataEnabled by viewModel.vitalsDataEnabled.collectAsStateWithLifecycle()
    val vitalsTempUnit by viewModel.vitalsTempUnit.collectAsStateWithLifecycle()
    val vitalsGlucoseUnit by viewModel.vitalsGlucoseUnit.collectAsStateWithLifecycle()
    val vitalsPermissionBannerState by viewModel.vitalsPermissionBannerState.collectAsStateWithLifecycle()
    val activityDistanceEnabled by viewModel.activityDistanceEnabled.collectAsStateWithLifecycle()
    val activityExerciseEnabled by viewModel.activityExerciseEnabled.collectAsStateWithLifecycle()
    val activityTotalCaloriesEnabled by viewModel.activityTotalCaloriesEnabled.collectAsStateWithLifecycle()
    val distanceUnit by viewModel.distanceUnit.collectAsStateWithLifecycle()
    val activityExtrasPermissionBannerState by viewModel.activityExtrasPermissionBannerState.collectAsStateWithLifecycle()
    val remindersConfig by viewModel.remindersConfig.collectAsStateWithLifecycle()
    val reminderPermissionBannerState by viewModel.reminderPermissionBannerState.collectAsStateWithLifecycle()
    val nutritionExportUiState by viewModel.nutritionExportUiState.collectAsStateWithLifecycle()
    val nutritionSnackbarResult by viewModel.nutritionSnackbarResult.collectAsStateWithLifecycle()
    val hydrationExportUiState by viewModel.hydrationExportUiState.collectAsStateWithLifecycle()
    val hydrationSnackbarResult by viewModel.hydrationSnackbarResult.collectAsStateWithLifecycle()
    val safetyConditionMode by viewModel.safetyConditionMode.collectAsStateWithLifecycle()
    val hydrationEnabled by viewModel.hydrationEnabled.collectAsStateWithLifecycle()
    val hydrationTargetMode by viewModel.hydrationTargetMode.collectAsStateWithLifecycle()
    val hydrationCustomTargetMl by viewModel.hydrationCustomTargetMl.collectAsStateWithLifecycle()
    val hydrationTrainingExtraMl by viewModel.hydrationTrainingExtraMl.collectAsStateWithLifecycle()
    val hydrationVolumeUnit by viewModel.hydrationVolumeUnit.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val permissionContract = remember(viewModel) { viewModel.createHealthConnectPermissionContract() }
    val permissionLauncher = if (permissionContract != null) {
        rememberLauncherForActivityResult(contract = permissionContract) { granted ->
            viewModel.onHealthConnectPermissionsResult(granted)
        }
    } else {
        null
    }

    LaunchedEffect(nutritionSnackbarResult) {
        val result = nutritionSnackbarResult ?: return@LaunchedEffect
        val messageRes = when (result) {
            NutritionExportSnackbarResult.REMOVED_SUCCESS ->
                R.string.hc_nutrition_remove_result_success
            NutritionExportSnackbarResult.REMOVE_NO_PERMISSION ->
                R.string.hc_nutrition_remove_result_no_permission
            NutritionExportSnackbarResult.UNAVAILABLE ->
                R.string.hc_nutrition_remove_result_unavailable
            NutritionExportSnackbarResult.REMOVE_ERROR ->
                R.string.hc_nutrition_remove_result_error
        }
        onShowMessage(context.getString(messageRes))
        viewModel.consumeNutritionSnackbarResult()
    }

    LaunchedEffect(hydrationSnackbarResult) {
        val result = hydrationSnackbarResult ?: return@LaunchedEffect
        val messageRes = when (result) {
            HydrationExportSnackbarResult.REMOVED_SUCCESS ->
                R.string.hc_hydration_remove_result_success
            HydrationExportSnackbarResult.REMOVE_NO_PERMISSION ->
                R.string.hc_hydration_remove_result_no_permission
            HydrationExportSnackbarResult.UNAVAILABLE ->
                R.string.hc_hydration_remove_result_unavailable
            HydrationExportSnackbarResult.REMOVE_ERROR ->
                R.string.hc_hydration_remove_result_error
        }
        onShowMessage(context.getString(messageRes))
        viewModel.consumeHydrationSnackbarResult()
    }

    val notificationPermissionLauncher = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        rememberLauncherForActivityResult(contract = ActivityResultContracts.RequestPermission()) { granted ->
            val activity = context.findActivity()
            val shouldShowRationale = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.POST_NOTIFICATIONS)
            } ?: false
            viewModel.onNotificationPermissionResult(granted, shouldShowRationale)
        }
    } else {
        null
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    val openNotificationSettings = {
        try {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
                }
            } else {
                Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val fallbackIntent = Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                context.startActivity(fallbackIntent)
            } catch (_: Exception) {}
        }
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onSettingsResumed(hasNotificationPermission = hasNotificationPermission())
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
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
                .testTag("settings_screen")
        ) {
            // Header with back arrow and title
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .size(MinTouchTarget)
                        .testTag("settings_back_button")
                ) {
                    LeafNavIconBox {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.width(Spacing8))

                Text(
                    text = stringResource(R.string.title_settings),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION 1: Appearance
            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_theme_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing16)
                ) {
                    Text(
                        text = stringResource(R.string.settings_section_appearance),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(Spacing12))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup()
                    ) {
                        ThemeOptionRow(
                            title = stringResource(R.string.theme_light),
                            selected = currentTheme == ThemeMode.LIGHT,
                            onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                            testTag = "theme_option_light"
                        )

                        Spacer(modifier = Modifier.height(Spacing8))

                        ThemeOptionRow(
                            title = stringResource(R.string.theme_dark),
                            selected = currentTheme == ThemeMode.DARK,
                            onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                            testTag = "theme_option_dark"
                        )
                    }

                    Spacer(modifier = Modifier.height(Spacing12))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(Spacing12))

                    Text(
                        text = stringResource(R.string.theme_style_section),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(Spacing8))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup()
                    ) {
                        ThemeOptionRow(
                            title = stringResource(R.string.theme_style_classic),
                            selected = currentVisualTheme == AppVisualTheme.CLASSIC,
                            onClick = { viewModel.setAppVisualTheme(AppVisualTheme.CLASSIC) },
                            testTag = "theme_style_classic"
                        )

                        Spacer(modifier = Modifier.height(Spacing8))

                        ThemeOptionRow(
                            title = stringResource(R.string.theme_style_editorial),
                            selected = currentVisualTheme == AppVisualTheme.EDITORIAL,
                            onClick = { viewModel.setAppVisualTheme(AppVisualTheme.EDITORIAL) },
                            testTag = "theme_style_editorial"
                        )
                    }

                    Spacer(modifier = Modifier.height(Spacing12))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(Spacing12))

                    Text(
                        text = stringResource(R.string.muscle_map_look_section),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(Spacing8))

                    val lookSegmentedColors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        inactiveContainerColor = MaterialTheme.colorScheme.surface,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurface,
                        activeBorderColor = MaterialTheme.colorScheme.outline,
                        inactiveBorderColor = MaterialTheme.colorScheme.outline
                    )
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("muscle_map_look_switch")
                    ) {
                        SegmentedButton(
                            selected = currentMuscleMapLook == MuscleMapLook.ORIGINAL,
                            onClick = { viewModel.setMuscleMapLook(MuscleMapLook.ORIGINAL) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            colors = lookSegmentedColors,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = MinTouchTarget)
                                .testTag("muscle_map_look_original"),
                            label = {
                                Text(
                                    text = stringResource(R.string.muscle_map_look_original),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                        SegmentedButton(
                            selected = currentMuscleMapLook == MuscleMapLook.STUDIO,
                            onClick = { viewModel.setMuscleMapLook(MuscleMapLook.STUDIO) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            colors = lookSegmentedColors,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = MinTouchTarget)
                                .testTag("muscle_map_look_studio"),
                            label = {
                                Text(
                                    text = stringResource(R.string.muscle_map_look_studio),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(Spacing8))

                    Text(
                        text = stringResource(R.string.muscle_map_look_helper),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("muscle_map_look_helper")
                    )

                    Spacer(modifier = Modifier.height(Spacing12))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(Spacing12))

                    LiquidGlassSettingsRows(
                        barEnabled = liquidGlassBarEnabled,
                        reduceOnPowerSave = liquidGlassReduceOnPowerSave,
                        onBarEnabledChange = viewModel::setLiquidGlassBarEnabled,
                        onReduceOnPowerSaveChange = viewModel::setLiquidGlassReduceOnPowerSave
                    )

                    Spacer(modifier = Modifier.height(Spacing12))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(Spacing12))

                    Text(
                        text = stringResource(R.string.app_language_section),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(Spacing8))

                    val languageOptions = listOf(
                        AppLanguage.SYSTEM to stringResource(R.string.app_language_system),
                        AppLanguage.ENGLISH to stringResource(R.string.app_language_english),
                        AppLanguage.ARABIC to stringResource(R.string.app_language_arabic)
                    )
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_language_switch")
                    ) {
                        languageOptions.forEachIndexed { index, (language, label) ->
                            val tag = when (language) {
                                AppLanguage.SYSTEM -> "app_language_system"
                                AppLanguage.ENGLISH -> "app_language_english"
                                AppLanguage.ARABIC -> "app_language_arabic"
                            }
                            SegmentedButton(
                                selected = currentAppLanguage == language,
                                onClick = {
                                    if (currentAppLanguage != language) {
                                        viewModel.setAppLanguage(language)
                                        context.findActivity()?.recreate()
                                    }
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = languageOptions.size
                                ),
                                colors = lookSegmentedColors,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = MinTouchTarget)
                                    .testTag(tag),
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION 1B: App Icon
            AppIconCard(
                options = launcherIconOptions,
                selectedIconId = selectedIconId,
                errorRes = iconSwitchErrorRes,
                onSelectOption = viewModel::selectLauncherIcon
            )

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION 2: Profile
            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_profile_card")
            ) {
                Column(modifier = Modifier.padding(Spacing16)) {
                    Text(
                        text = stringResource(R.string.settings_section_profile),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(Spacing8))

                    // Sex row
                    val sexStr = if (profileSettings.sex == Sex.MALE) stringResource(R.string.label_male) else stringResource(R.string.label_female)
                    SettingsNavigationRow(
                        title = stringResource(R.string.label_sex),
                        subtitle = stringResource(R.string.sex_reason_note),
                        value = sexStr,
                        onClick = onNavigateToProfile,
                        testTag = "settings_row_sex"
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Age row
                    val ageStr = profileSettings.ageYears?.toString() ?: stringResource(R.string.placeholder_en_dash)
                    SettingsNavigationRow(
                        title = stringResource(R.string.label_age),
                        value = ageStr,
                        onClick = onNavigateToProfile,
                        testTag = "settings_row_age"
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Height row
                    val heightStr = if (profileSettings.heightCm != null) {
                        if (profileSettings.heightUnit == HeightUnit.CM) {
                            stringResource(R.string.format_cm_value, String.format(Locale.US, "%.1f", profileSettings.heightCm))
                        } else {
                            val (f, i) = UnitConverters.cmToFtIn(profileSettings.heightCm!!)
                            stringResource(R.string.format_ft_in_value, f, String.format(Locale.US, "%.1f", i))
                        }
                    } else stringResource(R.string.placeholder_en_dash)
                    SettingsNavigationRow(
                        title = stringResource(R.string.label_height),
                        value = heightStr,
                        onClick = onNavigateToProfile,
                        testTag = "settings_row_height"
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Weight row
                    val weightStr = if (profileSettings.weightKg != null) {
                        if (profileSettings.weightUnit == WeightUnit.KG) {
                            stringResource(R.string.format_kg_value, String.format(Locale.US, "%.1f", profileSettings.weightKg))
                        } else {
                            stringResource(R.string.format_lb_value, String.format(Locale.US, "%.1f", UnitConverters.kgToLb(profileSettings.weightKg!!)))
                        }
                    } else stringResource(R.string.placeholder_en_dash)
                    SettingsNavigationRow(
                        title = stringResource(R.string.label_weight),
                        value = weightStr,
                        onClick = onNavigateToProfile,
                        testTag = "settings_row_weight"
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION 3: Activity and Goal
            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_activity_goal_card")
            ) {
                Column(modifier = Modifier.padding(Spacing16)) {
                    Text(
                        text = stringResource(R.string.settings_section_activity_goal),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(Spacing8))

                    // Activity Level row
                    val levelTitleRes = when (profileSettings.activityLevel) {
                        ActivityLevel.NO_ACTIVITY -> R.string.activity_no_activity
                        ActivityLevel.SEDENTARY -> R.string.activity_sedentary
                        ActivityLevel.LIGHTLY_ACTIVE -> R.string.activity_light
                        ActivityLevel.MODERATELY_ACTIVE -> R.string.activity_moderate
                        ActivityLevel.VERY_ACTIVE -> R.string.activity_very
                        ActivityLevel.CUSTOM -> R.string.activity_custom
                    }
                    SettingsNavigationRow(
                        title = stringResource(R.string.label_activity_level),
                        value = stringResource(levelTitleRes),
                        onClick = onNavigateToProfile,
                        testTag = "settings_row_activity_level"
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // BMR Formula row
                    val formulaTitleRes = if (profileSettings.bmrFormula == BmrFormula.MIFFLIN_ST_JEOR) {
                        R.string.formula_mifflin
                    } else {
                        R.string.formula_katch
                    }
                    SettingsNavigationRow(
                        title = stringResource(R.string.label_bmr_formula),
                        value = stringResource(formulaTitleRes),
                        onClick = onNavigateToProfile,
                        testTag = "settings_row_bmr_formula"
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Weight Goal row
                    val goalTitle = when (profileSettings.goal) {
                        WeightGoal.MAINTAIN -> stringResource(R.string.goal_maintain)
                        WeightGoal.GAIN -> stringResource(R.string.settings_goal_rate_kg_wk, stringResource(R.string.goal_gain), profileSettings.goalRateKgPerWeek)
                        WeightGoal.LOSE -> stringResource(R.string.settings_goal_rate_kg_wk, stringResource(R.string.goal_lose), profileSettings.goalRateKgPerWeek)
                    }
                    SettingsNavigationRow(
                        title = stringResource(R.string.label_weight_goal),
                        value = goalTitle,
                        onClick = onNavigateToProfile,
                        testTag = "settings_row_weight_goal"
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION 4: Daily Calorie Target
            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_calorie_target_card")
            ) {
                Column(modifier = Modifier.padding(Spacing16)) {
                    Text(
                        text = stringResource(R.string.settings_section_daily_target),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(Spacing8))

                    val targetValueStr = (calorieTarget?.roundToInt() ?: 2000).toString()
                    val targetNote = if (calorieTarget != null && isProfileSaved) {
                        stringResource(R.string.settings_target_calculated)
                    } else {
                        stringResource(R.string.settings_target_default)
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing8)
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.format_kcal, targetValueStr),
                                style = leafPick(MaterialTheme.typography.titleLarge) { LocalLeafTokens.current.monoLg },
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("settings_target_value_text")
                            )
                            Text(
                                text = targetNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(Spacing8))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing8),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = onNavigateToProfile,
                            shape = leafPick(CardShape) { leafButtonShape() },
                            colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_recalculate_button")
                        ) {
                            Text(text = stringResource(R.string.action_recalculate))
                        }
                        OutlinedButton(
                            onClick = viewModel::resetCalorieTarget,
                            shape = leafPick(CardShape) { leafButtonShape() },
                            colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                            border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_reset_target_button")
                        ) {
                            Text(text = stringResource(R.string.action_reset_target))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION: Nutrient Targets
            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_nutrient_targets_card")
            ) {
                Column(modifier = Modifier.padding(Spacing16)) {
                    Text(
                        text = stringResource(R.string.settings_section_targets),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(Spacing8))

                    SettingsNavigationRow(
                        title = stringResource(R.string.settings_nutrient_targets_title),
                        subtitle = stringResource(R.string.settings_nutrient_targets_subtitle),
                        value = "",
                        onClick = onNavigateToTargets,
                        testTag = "settings_row_nutrient_targets"
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Spacer(modifier = Modifier.height(Spacing4))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing12),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MinTouchTarget)
                            .clickable(role = Role.Switch) {
                                viewModel.setSafetyConditionMode(!safetyConditionMode)
                            }
                            .padding(vertical = Spacing8)
                            .testTag("settings_safety_condition_row")
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.safety_condition_mode_title),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.safety_condition_mode_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = safetyConditionMode,
                            onCheckedChange = { viewModel.setSafetyConditionMode(it) },
                            colors = appSwitchColors(),
                            thumbContent = appSwitchThumbContent(safetyConditionMode),
                            modifier = Modifier.testTag("settings_safety_condition_switch")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION 5: Units
            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_units_card")
            ) {
                Column(modifier = Modifier.padding(Spacing16)) {
                    Text(
                        text = stringResource(R.string.settings_section_units),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(Spacing8))

                    // Weight unit row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing8)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_units_weight),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing8)) {
                            val kgSelected = profileSettings.weightUnit == WeightUnit.KG
                            FilterChip(
                                selected = kgSelected,
                                onClick = { viewModel.setWeightUnit(WeightUnit.KG) },
                                label = { Text(stringResource(R.string.unit_kg)) },
                                shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                                colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                                border = leafPick(FilterChipDefaults.filterChipBorder(enabled = true, selected = kgSelected)) { leafFilterChipBorder(selected = kgSelected) },
                                modifier = Modifier.testTag("unit_kg_chip")
                            )
                            val lbSelected = profileSettings.weightUnit == WeightUnit.LB
                            FilterChip(
                                selected = lbSelected,
                                onClick = { viewModel.setWeightUnit(WeightUnit.LB) },
                                label = { Text(stringResource(R.string.unit_lb)) },
                                shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                                colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                                border = leafPick(FilterChipDefaults.filterChipBorder(enabled = true, selected = lbSelected)) { leafFilterChipBorder(selected = lbSelected) },
                                modifier = Modifier.testTag("unit_lb_chip")
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Height unit row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing8)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_units_height),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing8)) {
                            val cmSelected = profileSettings.heightUnit == HeightUnit.CM
                            FilterChip(
                                selected = cmSelected,
                                onClick = { viewModel.setHeightUnit(HeightUnit.CM) },
                                label = { Text(stringResource(R.string.unit_cm)) },
                                shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                                colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                                border = leafPick(FilterChipDefaults.filterChipBorder(enabled = true, selected = cmSelected)) { leafFilterChipBorder(selected = cmSelected) },
                                modifier = Modifier.testTag("unit_cm_chip")
                            )
                            val ftSelected = profileSettings.heightUnit == HeightUnit.FT_IN
                            FilterChip(
                                selected = ftSelected,
                                onClick = { viewModel.setHeightUnit(HeightUnit.FT_IN) },
                                label = { Text(stringResource(R.string.unit_ft_in)) },
                                shape = leafPick(FilterChipDefaults.shape) { leafChipShape() },
                                colors = leafPick(FilterChipDefaults.filterChipColors()) { leafFilterChipColors() },
                                border = leafPick(FilterChipDefaults.filterChipBorder(enabled = true, selected = ftSelected)) { leafFilterChipBorder(selected = ftSelected) },
                                modifier = Modifier.testTag("unit_ft_in_chip")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION: Hydration
            HydrationSettingsCard(
                enabled = hydrationEnabled,
                mode = hydrationTargetMode,
                customTargetMl = hydrationCustomTargetMl,
                trainingExtraMl = hydrationTrainingExtraMl,
                unit = hydrationVolumeUnit,
                onToggleEnabled = viewModel::setHydrationEnabled,
                onModeSelected = viewModel::setHydrationTargetMode,
                onCustomTargetMlChanged = viewModel::setHydrationCustomTargetMl,
                onTrainingExtraMlChanged = viewModel::setHydrationTrainingExtraMl,
                onUnitSelected = viewModel::setHydrationVolumeUnit
            )

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION: Barcode scanner
            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_scanner_card")
            ) {
                Column(modifier = Modifier.padding(Spacing16)) {
                    Text(
                        text = stringResource(R.string.settings_section_barcode_scanner),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(Spacing8))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing12),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MinTouchTarget)
                            .clickable {
                                viewModel.setOnlineBarcodeLookupEnabled(!onlineBarcodeLookupEnabled)
                            }
                            .padding(vertical = Spacing4)
                            .testTag("settings_online_barcode_row")
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_online_barcode_title),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(Spacing4))
                            Text(
                                text = stringResource(R.string.settings_online_barcode_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = onlineBarcodeLookupEnabled,
                            onCheckedChange = viewModel::setOnlineBarcodeLookupEnabled,
                            colors = appSwitchColors(),
                            thumbContent = appSwitchThumbContent(onlineBarcodeLookupEnabled),
                            modifier = Modifier.testTag("settings_online_barcode_switch")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION: Muscle mapping
            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_muscle_mapping_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing16)
                ) {
                    Text(
                        text = stringResource(R.string.settings_section_muscle_mapping),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(Spacing4))

                    Text(
                        text = stringResource(R.string.settings_muscle_mapping_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(Spacing12))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup()
                    ) {
                        MuscleMappingOptionRow(
                            title = stringResource(R.string.settings_muscle_mapping_groups),
                            selected = muscleMappingMode == MuscleMappingMode.GROUPS,
                            onClick = { viewModel.setMuscleMappingMode(MuscleMappingMode.GROUPS) },
                            testTag = "muscle_mapping_option_groups"
                        )

                        Spacer(modifier = Modifier.height(Spacing8))

                        MuscleMappingOptionRow(
                            title = stringResource(R.string.settings_muscle_mapping_detailed),
                            selected = muscleMappingMode == MuscleMappingMode.DETAILED,
                            onClick = { viewModel.setMuscleMappingMode(MuscleMappingMode.DETAILED) },
                            testTag = "muscle_mapping_option_detailed"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION: Rest timer
            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_rest_timer_card")
            ) {
                Column(modifier = Modifier.padding(Spacing16)) {
                    Text(
                        text = stringResource(R.string.rest_timer_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(Spacing8))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing12),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MinTouchTarget)
                            .clickable { viewModel.setRestTimerAutoStart(!restTimerAutoStart) }
                            .padding(vertical = Spacing4)
                            .testTag("settings_rest_timer_auto_start_row")
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.rest_timer_setting_auto_start),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(Spacing4))
                            Text(
                                text = stringResource(R.string.rest_timer_setting_auto_start_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = restTimerAutoStart,
                            onCheckedChange = viewModel::setRestTimerAutoStart,
                            colors = appSwitchColors(),
                            thumbContent = appSwitchThumbContent(restTimerAutoStart),
                            modifier = Modifier.testTag("settings_rest_timer_auto_start_switch")
                        )
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = Spacing8)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_rest_timer_duration_section")
                    ) {
                        Text(
                            text = stringResource(R.string.rest_timer_setting_default_duration),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(Spacing8))
                        val decDesc = stringResource(R.string.rest_timer_setting_decrease)
                        val incDesc = stringResource(R.string.rest_timer_setting_increase)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing8),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val decEnabled = restTimerDefaultSeconds > com.example.settings.data.AppSettings.REST_TIMER_MIN_SECONDS
                            OutlinedButton(
                                onClick = {
                                    viewModel.adjustRestTimerDefaultSeconds(
                                        -com.example.settings.data.AppSettings.REST_TIMER_STEP_SECONDS
                                    )
                                },
                                enabled = decEnabled,
                                shape = leafPick(ButtonDefaults.outlinedShape) { leafButtonShape() },
                                colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                                border = leafPick(ButtonDefaults.outlinedButtonBorder(decEnabled)) { leafOutlinedButtonBorder() },
                                contentPadding = PaddingValues(horizontal = Spacing12, vertical = Spacing8),
                                modifier = Modifier
                                    .defaultMinSize(minWidth = MinTouchTarget, minHeight = MinTouchTarget)
                                    .semantics { contentDescription = decDesc }
                                    .testTag("settings_rest_timer_minus_15")
                            ) {
                                Text(
                                    text = stringResource(R.string.rest_timer_action_minus_15),
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = stringResource(
                                    R.string.rest_timer_setting_duration_seconds,
                                    restTimerDefaultSeconds
                                ),
                                style = leafPick(MaterialTheme.typography.titleMedium) { LocalLeafTokens.current.monoMd },
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_rest_timer_duration_value")
                            )
                            val incEnabled = restTimerDefaultSeconds < com.example.settings.data.AppSettings.REST_TIMER_MAX_SECONDS
                            OutlinedButton(
                                onClick = {
                                    viewModel.adjustRestTimerDefaultSeconds(
                                        com.example.settings.data.AppSettings.REST_TIMER_STEP_SECONDS
                                    )
                                },
                                enabled = incEnabled,
                                shape = leafPick(ButtonDefaults.outlinedShape) { leafButtonShape() },
                                colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                                border = leafPick(ButtonDefaults.outlinedButtonBorder(incEnabled)) { leafOutlinedButtonBorder() },
                                contentPadding = PaddingValues(horizontal = Spacing12, vertical = Spacing8),
                                modifier = Modifier
                                    .defaultMinSize(minWidth = MinTouchTarget, minHeight = MinTouchTarget)
                                    .semantics { contentDescription = incDesc }
                                    .testTag("settings_rest_timer_plus_15")
                            ) {
                                Text(
                                    text = stringResource(R.string.rest_timer_action_plus_15),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = Spacing8)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing12),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MinTouchTarget)
                            .clickable { viewModel.setRestTimerVibrate(!restTimerVibrate) }
                            .padding(vertical = Spacing4)
                            .testTag("settings_rest_timer_vibrate_row")
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.rest_timer_setting_vibrate),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(Spacing4))
                            Text(
                                text = stringResource(R.string.rest_timer_setting_vibrate_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = restTimerVibrate,
                            onCheckedChange = viewModel::setRestTimerVibrate,
                            colors = appSwitchColors(),
                            thumbContent = appSwitchThumbContent(restTimerVibrate),
                            modifier = Modifier.testTag("settings_rest_timer_vibrate_switch")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION: Data / Export
            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_data_card")
            ) {
                Column(modifier = Modifier.padding(Spacing16)) {
                    Text(
                        text = stringResource(R.string.settings_section_data),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(Spacing8))

                    SettingsNavigationRow(
                        title = stringResource(R.string.settings_row_export_data),
                        subtitle = stringResource(R.string.settings_row_export_data_subtitle),
                        value = "",
                        onClick = onNavigateToExportData,
                        testTag = "settings_row_export_data"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val formattedLastBackup = com.example.backup.ui.formatTimestampForDisplay(lastBackupTimestampMs)
                    val backupSubtitle = if (formattedLastBackup != null) {
                        stringResource(R.string.settings_row_backup_restore_last_backup, formattedLastBackup)
                    } else {
                        stringResource(R.string.settings_row_backup_restore_no_backup)
                    }
                    SettingsNavigationRow(
                        title = stringResource(R.string.settings_row_backup_restore),
                        subtitle = backupSubtitle,
                        value = "",
                        onClick = onNavigateToBackupRestore,
                        testTag = "settings_row_backup_restore"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsNavigationRow(
                        title = stringResource(R.string.settings_row_health_connect),
                        subtitle = stringResource(R.string.settings_row_health_connect_subtitle),
                        value = "",
                        onClick = onNavigateToHealthConnect,
                        testTag = "settings_row_health_connect"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NutritionHealthConnectSection(
                        uiState = nutritionExportUiState,
                        onToggleWrite = { enabled ->
                            viewModel.onNutritionWriteToggled(enabled) { perms ->
                                permissionLauncher?.launch(perms)
                            }
                        },
                        onReRequestPermission = {
                            viewModel.onRequestNutritionPermissionClick { perms ->
                                permissionLauncher?.launch(perms)
                            }
                        },
                        onSyncNow = viewModel::onSyncNutritionNowClick,
                        onConfirmRemoveExported = viewModel::onRemoveExportedNutritionClick
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    HydrationHealthConnectSection(
                        uiState = hydrationExportUiState,
                        onToggleWrite = { enabled ->
                            viewModel.onHydrationWriteToggled(enabled) { perms ->
                                permissionLauncher?.launch(perms)
                            }
                        },
                        onReRequestPermission = {
                            viewModel.onRequestHydrationPermissionClick { perms ->
                                permissionLauncher?.launch(perms)
                            }
                        },
                        onSyncNow = viewModel::onSyncHydrationNowClick,
                        onConfirmRemoveExported = viewModel::onRemoveExportedHydrationClick
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION: Tracker activity (directly adjacent to Health Connect in Data / Export)
            TrackerActivityCard(
                enabled = trackerEnergyEnabled,
                mode = trackerEnergyMode,
                onToggle = viewModel::setTrackerEnergyEnabled,
                onModeSelected = viewModel::setTrackerEnergyMode,
                onOpenHealthConnect = onNavigateToHealthConnect
            )

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION: Sleep & vitals
            VitalsSettingsCard(
                enabled = vitalsDataEnabled,
                bannerState = vitalsPermissionBannerState,
                onToggle = { newEnabled ->
                    viewModel.onVitalsSwitchToggled(newEnabled) { perms ->
                        permissionLauncher?.launch(perms)
                    }
                },
                onGrantPermissions = {
                    viewModel.onGrantVitalsPermissionsClick { perms ->
                        permissionLauncher?.launch(perms)
                    }
                },
                onOpenHealthConnect = {
                    val settingsIntent = viewModel.createHealthConnectSettingsIntent()
                    if (vitalsPermissionBannerState == VitalsPermissionBannerState.DENIED_OPEN_SETTINGS &&
                        settingsIntent != null
                    ) {
                        try {
                            context.startActivity(settingsIntent)
                        } catch (_: Exception) {
                            onNavigateToHealthConnect()
                        }
                    } else {
                        onNavigateToHealthConnect()
                    }
                },
                temperatureUnit = vitalsTempUnit,
                bloodGlucoseUnit = vitalsGlucoseUnit,
                onTemperatureUnitSelected = viewModel::setVitalsTempUnit,
                onBloodGlucoseUnitSelected = viewModel::setVitalsGlucoseUnit
            )

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION: Activity & sessions
            ActivityExtrasSettingsCard(
                distanceEnabled = activityDistanceEnabled,
                exerciseEnabled = activityExerciseEnabled,
                totalCaloriesEnabled = activityTotalCaloriesEnabled,
                distanceUnit = distanceUnit,
                bannerState = activityExtrasPermissionBannerState,
                onToggleDistance = { enabled ->
                    viewModel.onActivityDistanceToggled(enabled) { perms ->
                        permissionLauncher?.launch(perms)
                    }
                },
                onToggleExercise = { enabled ->
                    viewModel.onActivityExerciseToggled(enabled) { perms ->
                        permissionLauncher?.launch(perms)
                    }
                },
                onToggleTotalCalories = { enabled ->
                    viewModel.onActivityTotalCaloriesToggled(enabled) { perms ->
                        permissionLauncher?.launch(perms)
                    }
                },
                onDistanceUnitSelected = viewModel::setDistanceUnit,
                onGrantPermissions = {
                    viewModel.onGrantActivityExtrasPermissionsClick { perms ->
                        permissionLauncher?.launch(perms)
                    }
                },
                onOpenHealthConnect = {
                    val settingsIntent = viewModel.createHealthConnectSettingsIntent()
                    if (activityExtrasPermissionBannerState == VitalsPermissionBannerState.DENIED_OPEN_SETTINGS &&
                        settingsIntent != null
                    ) {
                        try {
                            context.startActivity(settingsIntent)
                        } catch (_: Exception) {
                            onNavigateToHealthConnect()
                        }
                    } else {
                        onNavigateToHealthConnect()
                    }
                }
            )

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION: Reminders
            RemindersSettingsCard(
                config = remindersConfig,
                permissionBannerState = reminderPermissionBannerState,
                appLanguage = currentAppLanguage,
                onToggleMaster = { enabled ->
                    viewModel.setMasterRemindersEnabled(
                        enabled = enabled,
                        hasPermission = hasNotificationPermission(),
                        onRequestPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher?.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                },
                onToggleReminder = { id, enabled ->
                    viewModel.toggleReminder(
                        id = id,
                        enabled = enabled,
                        hasPermission = hasNotificationPermission(),
                        onRequestPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher?.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                },
                onUpdateTime = viewModel::updateReminderTime,
                onUpdateDays = viewModel::updateReminderDays,
                onGrantPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher?.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onOpenNotificationSettings = openNotificationSettings
            )

            Spacer(modifier = Modifier.height(Spacing16))

            // SECTION 6: About
            val developerOptionsUnlocked by viewModel.developerOptionsUnlocked.collectAsStateWithLifecycle()
            var tapCount by remember { mutableStateOf(0) }
            var lastTapTime by remember { mutableStateOf(0L) }

            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_about_card")
            ) {
                Column(modifier = Modifier.padding(Spacing16)) {
                    Text(
                        text = stringResource(R.string.settings_section_about),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(Spacing8))
                    Text(
                        text = stringResource(R.string.about_app_version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MinTouchTarget)
                            .clickable {
                                val now = System.currentTimeMillis()
                                if (now - lastTapTime > 3000L) {
                                    tapCount = 1
                                } else {
                                    tapCount++
                                }
                                lastTapTime = now
                                val tapsLeft = 10 - tapCount
                                if (tapCount >= 10) {
                                    tapCount = 0
                                    viewModel.setDeveloperOptionsUnlocked(true)
                                    android.widget.Toast.makeText(
                                        context,
                                        context.getString(R.string.developer_options_unlocked_toast),
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                } else if (tapsLeft <= 5) {
                                    android.widget.Toast.makeText(
                                        context,
                                        context.getString(R.string.developer_options_taps_left, tapsLeft),
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            .padding(vertical = Spacing4)
                            .testTag("about_version_row")
                    )
                    Spacer(modifier = Modifier.height(Spacing4))
                    Text(
                        text = stringResource(R.string.about_nutrition_source),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(Spacing8))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(Spacing8))
                    SettingsNavigationRow(
                        title = stringResource(R.string.settings_row_licenses),
                        value = "",
                        onClick = onNavigateToLicenses,
                        testTag = "open_source_licenses_row"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsNavigationRow(
                        title = stringResource(R.string.settings_row_personal_use_notice),
                        value = "",
                        onClick = onNavigateToLicenses,
                        testTag = "settings_row_personal_use_notice"
                    )
                    if (developerOptionsUnlocked) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(Spacing8))
                        Text(
                            text = stringResource(R.string.settings_section_developer_options),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.height(Spacing4))
                        SettingsNavigationRow(
                            title = stringResource(R.string.settings_row_muscle_3d_lab),
                            value = "",
                            onClick = onNavigateToMuscle3dLab,
                            testTag = "settings_row_muscle_3d_lab"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsNavigationRow(
                            title = stringResource(R.string.settings_row_diagnostics),
                            subtitle = stringResource(R.string.settings_row_diagnostics_subtitle),
                            value = "",
                            onClick = onNavigateToDiagnostics,
                            testTag = "settings_row_diagnostics"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val arabicPdfEnabled by viewModel.arabicPdfEnabled.collectAsStateWithLifecycle()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MinTouchTarget)
                                .clickable { viewModel.setArabicPdfEnabled(!arabicPdfEnabled) }
                                .padding(vertical = Spacing4)
                                .testTag("settings_row_arabic_pdf")
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.developer_setting_arabic_pdf),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.developer_setting_arabic_pdf_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = arabicPdfEnabled,
                                onCheckedChange = { viewModel.setArabicPdfEnabled(it) },
                                colors = appSwitchColors(),
                                thumbContent = appSwitchThumbContent(arabicPdfEnabled),
                                modifier = Modifier.testTag("settings_arabic_pdf_switch")
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsNavigationRow(
                            title = stringResource(R.string.action_hide_developer_options),
                            value = "",
                            onClick = { viewModel.setDeveloperOptionsUnlocked(false) },
                            testTag = "settings_row_hide_developer_options"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing32))
        }
    }
}

@Composable
private fun SettingsNavigationRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    testTag: String,
    subtitle: String? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clickable(onClick = onClick)
            .padding(vertical = Spacing8)
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(Spacing8))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ThemeOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .padding(horizontal = Spacing8, vertical = Spacing8)
            .testTag(testTag)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
                unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

@Composable
private fun MuscleMappingOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .padding(horizontal = Spacing8, vertical = Spacing8)
            .testTag(testTag)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .padding(end = Spacing8)
        )

        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
                unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppIconCard(
    options: List<LauncherIconOption>,
    selectedIconId: String,
    errorRes: Int?,
    onSelectOption: (LauncherIconOption) -> Unit
) {
    Card(
        shape = leafPick(CardShape) { leafCardShape() },
        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
        border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
        elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_app_icon_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing16)
        ) {
            Text(
                text = stringResource(R.string.app_icon_section_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(Spacing12))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing12),
                verticalArrangement = Arrangement.spacedBy(Spacing12),
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
            ) {
                for (option in options) {
                    LauncherIconTile(
                        option = option,
                        selected = option.id == selectedIconId,
                        onClick = { onSelectOption(option) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing12))

            Text(
                text = stringResource(R.string.app_icon_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("settings_app_icon_hint")
            )

            if (errorRes != null) {
                Spacer(modifier = Modifier.height(Spacing8))
                Text(
                    text = stringResource(errorRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("settings_app_icon_error")
                )
            }
        }
    }
}

@Composable
private fun LauncherIconTile(
    option: LauncherIconOption,
    selected: Boolean,
    onClick: () -> Unit
) {
    val label = stringResource(option.labelRes)
    val stateDesc = if (selected) {
        stringResource(R.string.app_icon_state_selected)
    } else {
        stringResource(R.string.app_icon_state_not_selected)
    }
    Surface(
        shape = leafPick(CardShape) { leafCardShape() },
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            leafPick(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)) { LocalLeafTokens.current.cardContainerColor }
        },
        border = BorderStroke(
            width = if (selected) Spacing2 else leafPick(CardBorderWidth) { LocalLeafTokens.current.cardBorderWidth },
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                leafPick(MaterialTheme.colorScheme.outline) { LocalLeafTokens.current.cardBorderColor }
            }
        ),
        modifier = Modifier
            .widthIn(min = 120.dp, max = 160.dp)
            .defaultMinSize(minHeight = MinTouchTarget)
            .semantics(mergeDescendants = true) {
                stateDescription = stateDesc
            }
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .testTag("settings_app_icon_option_${option.id}")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = Spacing12, vertical = Spacing12)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(72.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(colorResource(option.previewBackgroundColorRes))
                ) {
                    Image(
                        painter = painterResource(option.previewForegroundRes),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (selected) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(24.dp)
                            .testTag("settings_app_icon_badge_${option.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .padding(4.dp)
                                .fillMaxSize()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing8))

            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 3
            )
        }
    }
}

@Composable
private fun TrackerActivityCard(
    enabled: Boolean,
    mode: TrackerEnergyMode,
    onToggle: (Boolean) -> Unit,
    onModeSelected: (TrackerEnergyMode) -> Unit,
    onOpenHealthConnect: () -> Unit
) {
    Card(
        shape = leafPick(CardShape) { leafCardShape() },
        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
        border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
        elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_tracker_activity_card")
    ) {
        Column(modifier = Modifier.padding(Spacing16)) {
            Text(
                text = stringResource(R.string.tracker_energy_section_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(Spacing8))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing12),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget)
                    .clickable { onToggle(!enabled) }
                    .padding(vertical = Spacing4)
                    .testTag("settings_tracker_activity_row")
            ) {
                Text(
                    text = stringResource(R.string.tracker_energy_setting_enable),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    colors = appSwitchColors(),
                    thumbContent = appSwitchThumbContent(enabled),
                    modifier = Modifier.testTag("settings_tracker_activity_switch")
                )
            }

            Spacer(modifier = Modifier.height(Spacing4))

            Text(
                text = stringResource(R.string.tracker_energy_explanation),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("settings_tracker_activity_desc")
            )

            Spacer(modifier = Modifier.height(Spacing12))

            Text(
                text = stringResource(R.string.tracker_energy_mode_label),
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                }
            )

            Spacer(modifier = Modifier.height(Spacing4))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .testTag("settings_tracker_energy_mode_group")
            ) {
                TrackerEnergyModeRow(
                    title = stringResource(R.string.tracker_energy_mode_extra_room),
                    description = stringResource(R.string.tracker_energy_mode_extra_room_desc),
                    selected = mode == TrackerEnergyMode.EXTRA_ROOM,
                    enabled = enabled,
                    onClick = { onModeSelected(TrackerEnergyMode.EXTRA_ROOM) },
                    testTag = "settings_tracker_mode_extra_room"
                )
                Spacer(modifier = Modifier.height(Spacing4))
                TrackerEnergyModeRow(
                    title = stringResource(R.string.tracker_energy_mode_dynamic_budget),
                    description = stringResource(R.string.tracker_energy_mode_dynamic_budget_desc),
                    selected = mode == TrackerEnergyMode.DYNAMIC_BUDGET,
                    enabled = enabled,
                    onClick = { onModeSelected(TrackerEnergyMode.DYNAMIC_BUDGET) },
                    testTag = "settings_tracker_mode_dynamic_budget"
                )
            }

            Spacer(modifier = Modifier.height(Spacing8))

            Text(
                text = stringResource(R.string.tracker_energy_accuracy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_tracker_accuracy_note")
            )

            Spacer(modifier = Modifier.height(Spacing4))

            TextButton(
                onClick = onOpenHealthConnect,
                contentPadding = PaddingValues(horizontal = Spacing8, vertical = Spacing4),
                modifier = Modifier
                    .heightIn(min = MinTouchTarget)
                    .testTag("settings_tracker_activity_open_hc_button")
            ) {
                Text(
                    text = stringResource(R.string.tracker_energy_open_health_connect),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun TrackerEnergyModeRow(
    title: String,
    description: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val stateLabel = when {
        !enabled && selected -> stringResource(R.string.tracker_energy_state_disabled_selected)
        !enabled -> stringResource(R.string.tracker_energy_state_disabled_not_selected)
        selected -> stringResource(R.string.app_icon_state_selected)
        else -> stringResource(R.string.app_icon_state_not_selected)
    }
    val textAlpha = if (enabled) 1f else 0.38f

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            )
            .semantics { stateDescription = stateLabel }
            .padding(vertical = Spacing4)
            .testTag(testTag)
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
                unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledSelectedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                disabledUnselectedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            )
        )
        Spacer(modifier = Modifier.width(Spacing8))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = textAlpha)
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = textAlpha)
            )
        }
    }
}
