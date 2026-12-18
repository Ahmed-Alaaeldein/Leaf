package com.example.settings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.example.R
import com.example.ui.components.appSwitchColors
import com.example.ui.components.appSwitchThumbContent
import com.example.ui.theme.MinTouchTarget
import com.example.ui.theme.Spacing12
import com.example.ui.theme.Spacing4
import com.example.ui.theme.Spacing8

private const val DISABLED_TEXT_ALPHA = 0.38f

@Composable
internal fun LiquidGlassSettingsRows(
    barEnabled: Boolean,
    reduceOnPowerSave: Boolean,
    onBarEnabledChange: (Boolean) -> Unit,
    onReduceOnPowerSaveChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing12),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget)
                .clickable(role = Role.Switch) { onBarEnabledChange(!barEnabled) }
                .padding(vertical = Spacing4)
                .testTag("settings_row_liquid_glass_bar")
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.liquid_glass_bar_title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(Spacing4))
                Text(
                    text = stringResource(R.string.liquid_glass_bar_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = barEnabled,
                onCheckedChange = onBarEnabledChange,
                colors = appSwitchColors(),
                thumbContent = appSwitchThumbContent(barEnabled),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("settings_liquid_glass_bar_switch")
            )
        }

        Spacer(modifier = Modifier.height(Spacing8))

        val secondaryTitleColor = if (barEnabled) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DISABLED_TEXT_ALPHA)
        }
        val secondaryHelpColor = if (barEnabled) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DISABLED_TEXT_ALPHA)
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing12),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget)
                .then(
                    if (barEnabled) {
                        Modifier.clickable(role = Role.Switch) {
                            onReduceOnPowerSaveChange(!reduceOnPowerSave)
                        }
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = Spacing4)
                .testTag("settings_row_liquid_glass_reduce_power_save")
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.liquid_glass_reduce_power_save_title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = secondaryTitleColor
                )
                Spacer(modifier = Modifier.height(Spacing4))
                Text(
                    text = stringResource(R.string.liquid_glass_reduce_power_save_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryHelpColor
                )
            }
            Switch(
                checked = reduceOnPowerSave,
                onCheckedChange = onReduceOnPowerSaveChange,
                enabled = barEnabled,
                colors = appSwitchColors(),
                thumbContent = appSwitchThumbContent(reduceOnPowerSave),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("settings_liquid_glass_reduce_power_save_switch")
            )
        }
    }
}
