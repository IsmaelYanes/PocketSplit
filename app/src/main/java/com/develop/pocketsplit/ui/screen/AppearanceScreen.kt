package com.develop.pocketsplit.ui.screen

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.develop.pocketsplit.R
import com.develop.pocketsplit.model.AppSettings
import com.develop.pocketsplit.model.ThemeMode
import com.develop.pocketsplit.ui.components.SettingsHeader
import com.develop.pocketsplit.ui.components.SettingsOption
import com.develop.pocketsplit.ui.components.SettingsRadioGroup
import com.develop.pocketsplit.ui.components.SettingsSwitchRow
import com.develop.pocketsplit.ui.theme.PocketSplitTheme
import com.develop.pocketsplit.ui.viewmodel.SettingsViewModel

@Composable
fun AppearanceScreen(
    onBack: () -> Unit,
    settingsViewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

    AppearanceContent(
        settings = settings,
        modifier = modifier,
        onBack = onBack,
        onThemeModeChange = settingsViewModel::setThemeMode,
        onDynamicColorChange = settingsViewModel::setDynamicColor
    )
}

@Composable
fun AppearanceContent(
    settings: AppSettings,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onThemeModeChange: (ThemeMode) -> Unit = {},
    onDynamicColorChange: (Boolean) -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SettingsHeader(
            title = stringResource(R.string.settings_appearance),
            onBack = onBack
        )

        SettingsRadioGroup(
            title = stringResource(R.string.settings_theme_title),
            options = listOf(
                SettingsOption(ThemeMode.SYSTEM, stringResource(R.string.settings_theme_system)),
                SettingsOption(ThemeMode.LIGHT, stringResource(R.string.settings_theme_light)),
                SettingsOption(ThemeMode.DARK, stringResource(R.string.settings_theme_dark))
            ),
            selected = settings.themeMode,
            onSelect = onThemeModeChange
        )

        // Los colores dinámicos existen desde Android 12 (API 31).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SettingsSwitchRow(
                title = stringResource(R.string.settings_dynamic_color),
                supportingText = stringResource(
                    if (settings.highContrast) {
                        R.string.settings_dynamic_color_unavailable
                    } else {
                        R.string.settings_dynamic_color_description
                    }
                ),
                checked = settings.dynamicColor && !settings.highContrast,
                enabled = !settings.highContrast,
                onCheckedChange = onDynamicColorChange
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AppearanceScreenPreview() {
    PocketSplitTheme { AppearanceContent(settings = AppSettings()) }
}