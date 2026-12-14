package com.develop.pocketsplit.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.develop.pocketsplit.R
import com.develop.pocketsplit.model.AppSettings
import com.develop.pocketsplit.model.TextScale
import com.develop.pocketsplit.ui.components.SettingsHeader
import com.develop.pocketsplit.ui.components.SettingsOption
import com.develop.pocketsplit.ui.components.SettingsRadioGroup
import com.develop.pocketsplit.ui.components.SettingsSwitchRow
import com.develop.pocketsplit.ui.theme.PocketSplitTheme
import com.develop.pocketsplit.ui.viewmodel.SettingsViewModel

@Composable
fun AccessibilityScreen(
    onBack: () -> Unit,
    settingsViewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

    AccessibilityContent(
        settings = settings,
        modifier = modifier,
        onBack = onBack,
        onHighContrastChange = settingsViewModel::setHighContrast,
        onTextScaleChange = settingsViewModel::setTextScale,
        onReduceMotionChange = settingsViewModel::setReduceMotion
    )
}

@Composable
fun AccessibilityContent(
    settings: AppSettings,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onHighContrastChange: (Boolean) -> Unit = {},
    onTextScaleChange: (TextScale) -> Unit = {},
    onReduceMotionChange: (Boolean) -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SettingsHeader(
            title = stringResource(R.string.settings_accessibility),
            onBack = onBack
        )

        SettingsSwitchRow(
            title = stringResource(R.string.settings_high_contrast),
            supportingText = stringResource(R.string.settings_high_contrast_description),
            checked = settings.highContrast,
            onCheckedChange = onHighContrastChange
        )

        SettingsRadioGroup(
            title = stringResource(R.string.settings_text_size_title),
            options = listOf(
                SettingsOption(TextScale.NORMAL, stringResource(R.string.settings_text_size_normal)),
                SettingsOption(TextScale.LARGE, stringResource(R.string.settings_text_size_large)),
                SettingsOption(TextScale.EXTRA_LARGE, stringResource(R.string.settings_text_size_extra_large)),
                SettingsOption(TextScale.MAXIMUM, stringResource(R.string.settings_text_size_maximum))
            ),
            selected = settings.textScale,
            onSelect = onTextScaleChange
        )

        // Vista previa: el texto cambia de tamaño al instante, porque la escala se aplica en el tema.
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Text(
                text = stringResource(R.string.settings_text_size_sample),
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyLarge
            )
        }

        SettingsSwitchRow(
            title = stringResource(R.string.settings_reduce_motion),
            supportingText = stringResource(R.string.settings_reduce_motion_description),
            checked = settings.reduceMotion,
            onCheckedChange = onReduceMotionChange
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AccessibilityScreenPreview() {
    PocketSplitTheme { AccessibilityContent(settings = AppSettings()) }
}