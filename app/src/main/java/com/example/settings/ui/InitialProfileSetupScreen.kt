package com.example.settings.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.example.R
import com.example.ui.theme.*

@Composable
fun InitialProfileSetupScreen(
    onCalculateTarget: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing24, vertical = Spacing32),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = ScreenMaxWidth),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.title_initial_setup),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("initial_setup_title")
            )

            Spacer(modifier = Modifier.height(Spacing12))

            Text(
                text = stringResource(R.string.initial_setup_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("initial_setup_subtitle")
            )

            Spacer(modifier = Modifier.height(Spacing32))

            Button(
                onClick = onCalculateTarget,
                shape = leafPick(CardShape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) { leafPrimaryButtonColors() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("initial_setup_calculate_button")
            ) {
                Text(
                    text = stringResource(R.string.action_calculate_my_target),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Spacer(modifier = Modifier.height(Spacing12))

            OutlinedButton(
                onClick = onSkip,
                shape = leafPick(CardShape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                border = leafPick(ButtonDefaults.outlinedButtonBorder(enabled = true)) { leafOutlinedButtonBorder() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("initial_setup_skip_button")
            ) {
                Text(
                    text = stringResource(R.string.action_skip_for_now),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
