package com.develop.pocketsplit.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.develop.pocketsplit.data.local.SettingsPreferences
import com.develop.pocketsplit.model.AppSettings
import com.develop.pocketsplit.model.TextScale
import com.develop.pocketsplit.model.ThemeMode
import kotlinx.coroutines.flow.StateFlow

/**
 * Preferencias de apariencia y accesibilidad. Se obtiene con el ámbito de la Activity
 * para que el tema reaccione al instante a los cambios hechos en Ajustes.
 */
class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = SettingsPreferences(application)

    val settings: StateFlow<AppSettings> = preferences.settings

    fun setThemeMode(mode: ThemeMode) = preferences.update { it.copy(themeMode = mode) }

    fun setDynamicColor(enabled: Boolean) = preferences.update { it.copy(dynamicColor = enabled) }

    fun setHighContrast(enabled: Boolean) = preferences.update { it.copy(highContrast = enabled) }

    fun setTextScale(scale: TextScale) = preferences.update { it.copy(textScale = scale) }

    fun setReduceMotion(enabled: Boolean) = preferences.update { it.copy(reduceMotion = enabled) }

    fun resetToDefaults() = preferences.reset()
}