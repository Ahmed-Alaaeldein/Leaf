package com.example.healthconnect.ui

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.WorkoutFitnessApplication
import com.example.ui.theme.*
import com.example.util.LocaleHelper
import kotlinx.coroutines.launch

class PermissionsRationaleActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.localized(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as WorkoutFitnessApplication
        val themeMode = app.container.appSettings.themeMode.value
        val visualTheme = app.container.appSettings.appVisualTheme.value
        val muscleMapLook = app.container.appSettings.muscleMapLook.value
        val bgColor = resolveThemeBackgroundColor(themeMode, visualTheme).toArgb()
        window.setBackgroundDrawable(ColorDrawable(bgColor))

        val gateway = app.container.healthConnectGateway

        setContent {
            val snackbarHostState = remember { SnackbarHostState() }
            val coroutineScope = rememberCoroutineScope()
            WorkoutFitnessTheme(
                themeMode = themeMode,
                visualTheme = visualTheme,
                muscleMapLook = muscleMapLook
            ) {
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { LeafSnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    PermissionsRationaleContent(
                        onOpenSettingsClick = {
                            openHealthConnectSettings(
                                context = this@PermissionsRationaleActivity,
                                intent = gateway.createHealthConnectSettingsIntent()
                            ) { message ->
                                coroutineScope.launch { snackbarHostState.showSnackbar(message) }
                            }
                        },
                        onDoneClick = { finish() },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun PermissionsRationaleContent(
    onOpenSettingsClick: () -> Unit,
    onDoneClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing16, vertical = Spacing16),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = ScreenMaxWidth)
                .testTag("health_connect_rationale_activity_root"),
            verticalArrangement = Arrangement.spacedBy(Spacing16)
        ) {
            Text(
                text = stringResource(R.string.title_health_connect),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation(defaultElevation = CardElevation)) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing16),
                    verticalArrangement = Arrangement.spacedBy(Spacing12)
                ) {
                    Text(
                        text = stringResource(R.string.health_connect_rationale_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.health_connect_rationale_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.health_connect_rationale_body_measurements_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.health_connect_rationale_write_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outlineVariant)) { leafCardBorder() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing16),
                    verticalArrangement = Arrangement.spacedBy(Spacing8)
                ) {
                    Text(
                        text = stringResource(R.string.health_connect_privacy_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.health_connect_privacy_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing8))

            OutlinedButton(
                onClick = onOpenSettingsClick,
                shape = leafPick(CardShape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                border = leafPick(ButtonDefaults.outlinedButtonBorder(true)) { leafOutlinedButtonBorder() },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget)
                    .testTag("health_connect_rationale_open_settings_button")
            ) {
                Text(text = stringResource(R.string.health_connect_action_open_settings))
            }

            Button(
                onClick = onDoneClick,
                shape = leafPick(CardShape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget)
                    .testTag("health_connect_rationale_done_button")
            ) {
                Text(text = stringResource(R.string.health_connect_action_done))
            }

            Spacer(modifier = Modifier.height(Spacing24))
        }
    }
}
